package com.artvanced.brickline.ui.cutliner

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import com.artvanced.brickline.core.contour.Vec2
import com.artvanced.brickline.export.ExportFormat
import com.artvanced.brickline.ui.common.ExportOption
import com.artvanced.brickline.ui.common.ExportPanelContent
import com.artvanced.brickline.ui.common.ImageFit
import com.artvanced.brickline.ui.common.ShareEventsEffect
import com.artvanced.brickline.ui.common.rememberSaveDocument
import com.artvanced.brickline.ui.glass.GlassDialog
import com.artvanced.brickline.ui.glass.GlassOverlayPanel
import com.artvanced.brickline.ui.glass.GlassShapeLarge
import com.artvanced.brickline.ui.glass.GlassTextField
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
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var exportOpen by rememberSaveable { mutableStateOf(false) }
    val nf1 = remember { NumberFormat.getNumberInstance(Locale.GERMANY).apply { maximumFractionDigits = 1 } }
    // Finger tolerance for hit-testing, converted to image pixels at the current zoom.
    val fingerTolerancePx = with(density) { 24.dp.toPx() }
    val lassoStepPx = with(density) { 4.dp.toPx() }
    fun fit(img: android.graphics.Bitmap): ImageFit? =
        if (canvasSize == IntSize.Zero) null
        else ImageFit(Size(img.width.toFloat(), img.height.toFloat()), Size(canvasSize.width.toFloat(), canvasSize.height.toFloat()), zoom.zoom, zoom.pan)
    ShareEventsEffect(vm.shareEvents)
    val saveDocument = rememberSaveDocument { _, uri -> vm.exportSvg(uri) }
    val shareTitle = stringResource(R.string.action_share)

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
                    selected = state.selected,
                    zoom = zoom,
                    overlay = CanvasOverlay(lasso = state.lasso, scalePoints = state.scalePoints),
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(top = 56.dp, bottom = 120.dp)
                        .onSizeChanged { canvasSize = it }
                        .cutlinerGestures(
                            tool = state.tool,
                            zoom = zoom,
                            onTap = { v ->
                                sheetExpanded = false
                                val f = fit(img) ?: return@cutlinerGestures
                                val changed = vm.tapAt(f.toImage(v).toVec2(), fingerTolerancePx / f.scale)
                                if (changed) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            },
                            onLasso = { pts ->
                                sheetExpanded = false
                                val f = fit(img) ?: return@cutlinerGestures
                                vm.updateLasso(pts.map { f.toImage(it).toVec2() })
                            },
                            onLassoEnd = { pts ->
                                val f = fit(img) ?: return@cutlinerGestures
                                val added = vm.finishLasso(pts.map { f.toImage(it).toVec2() }, lassoStepPx / f.scale)
                                if (added > 0) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            },
                        ),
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

            // ---- Floating tool rail ----
            ToolRail(
                state = state,
                onTool = vm::setTool,
                onDelete = {
                    if (vm.deleteSelected() > 0) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                },
                onDeselect = vm::clearSelection,
                onExport = { exportOpen = true },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .safeDrawingPadding()
                    .padding(end = 16.dp, top = 68.dp),
            )

            // ---- Tool hint / selection pill ----
            val hint = when {
                state.selected.isNotEmpty() -> stringResource(R.string.cut_selected, state.selected.size)
                state.tool == CutTool.Lasso -> stringResource(R.string.cut_lasso_hint)
                state.tool == CutTool.Scale && state.scalePoints.size == 1 -> stringResource(R.string.cut_scale_second)
                state.tool == CutTool.Scale -> stringResource(R.string.cut_scale_hint)
                else -> null
            }
            AnimatedVisibility(
                hint != null && !state.computing,
                enter = fadeIn(), exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 68.dp, start = 16.dp, end = 80.dp),
            ) {
                Text(
                    hint.orEmpty(),
                    style = GlassTheme.typography.label,
                    color = colors.content,
                    modifier = Modifier.glass(GlassPill, elevation = 8.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                )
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

        // ---- SVG export panel ----
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                .widthIn(max = 600.dp),
        ) {
            val img = state.image
            val mmPerPx = state.mmPerPx
            GlassOverlayPanel(
                visible = exportOpen && img != null,
                title = stringResource(R.string.cut_export_title),
                subtitle = stringResource(R.string.cut_summary, state.contours.size),
                onClose = { exportOpen = false },
            ) {
                val note = if (img != null && mmPerPx != null) {
                    stringResource(R.string.cut_svg_mm, nf1.format(img.width * mmPerPx), nf1.format(img.height * mmPerPx))
                } else stringResource(R.string.cut_svg_px_hint)
                ExportPanelContent(
                    options = listOf(ExportOption(ExportFormat.SVG, stringResource(R.string.export_svg), GlassIcons.Cut)),
                    busy = state.exporting,
                    onSave = { saveDocument(it, vm.suggestedFileName()) },
                    onShare = { vm.shareSvg(shareTitle) },
                    note = note,
                )
            }
        }

        // ---- Reference length dialog ----
        ScaleDialog(
            visible = state.scaleDialog,
            pixelDistance = state.scalePoints.takeIf { it.size == 2 }?.let { it[0].dist(it[1]) } ?: 0f,
            onCancel = vm::cancelScale,
            onConfirm = { mm ->
                if (vm.confirmScale(mm)) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            },
        )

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
            valueText = state.mmPerPx?.let { k -> nf.format(p.minArea * k * k) + " mm²" } ?: "${p.minArea.roundToInt()} px²",
        )
    }
    val k = state.mmPerPx
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Icon(GlassIcons.Ruler, null, tint = GlassTheme.colors.contentSecondary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        val df = remember { NumberFormat.getNumberInstance(Locale.GERMANY).apply { maximumFractionDigits = 4 } }
        Text(
            if (k != null && img != null) {
                stringResource(R.string.cut_scale_set, df.format(k), nf.format(img.width * k), nf.format(img.height * k))
            } else stringResource(R.string.cut_scale_none),
            style = GlassTheme.typography.caption,
            color = GlassTheme.colors.contentSecondary,
        )
    }
}

@Composable
private fun ToolRail(
    state: CutlinerUiState,
    onTool: (CutTool) -> Unit,
    onDelete: () -> Unit,
    onDeselect: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.glass(GlassShapeLarge, elevation = 12.dp).padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassIconButton(GlassIcons.Pointer, stringResource(R.string.cut_tool_select), { onTool(CutTool.Select) },
            selected = state.tool == CutTool.Select, style = GlassButtonStyle.Ghost, size = 44.dp)
        GlassIconButton(GlassIcons.Lasso, stringResource(R.string.cut_tool_lasso), { onTool(CutTool.Lasso) },
            selected = state.tool == CutTool.Lasso, style = GlassButtonStyle.Ghost, size = 44.dp)
        GlassIconButton(GlassIcons.Ruler, stringResource(R.string.cut_tool_scale), { onTool(CutTool.Scale) },
            selected = state.tool == CutTool.Scale, style = GlassButtonStyle.Ghost, size = 44.dp)
        AnimatedVisibility(state.selected.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.padding(vertical = 2.dp).width(28.dp).height(1.dp).background(GlassTheme.colors.contentTertiary.copy(alpha = 0.35f)).align(Alignment.CenterHorizontally))
                GlassIconButton(GlassIcons.Delete, stringResource(R.string.cut_delete), onDelete, style = GlassButtonStyle.Danger, size = 44.dp)
                GlassIconButton(GlassIcons.Close, stringResource(R.string.cut_deselect), onDeselect, style = GlassButtonStyle.Ghost, size = 44.dp)
            }
        }
        Box(Modifier.padding(vertical = 2.dp).width(28.dp).height(1.dp).background(GlassTheme.colors.contentTertiary.copy(alpha = 0.35f)))
        GlassIconButton(GlassIcons.Download, stringResource(R.string.action_export), onExport,
            enabled = state.contours.isNotEmpty(), style = GlassButtonStyle.Accent, size = 44.dp)
    }
}

@Composable
private fun ScaleDialog(visible: Boolean, pixelDistance: Float, onCancel: () -> Unit, onConfirm: (Double) -> Unit) {
    var text by rememberSaveable(visible) { mutableStateOf("") }
    val nf = remember { NumberFormat.getNumberInstance(Locale.GERMANY).apply { maximumFractionDigits = 1 } }
    GlassDialog(visible = visible, title = stringResource(R.string.cut_scale_title), onDismiss = onCancel) {
        Text(stringResource(R.string.cut_scale_points, nf.format(pixelDistance)), style = GlassTheme.typography.caption,
            color = GlassTheme.colors.contentSecondary)
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.cut_scale_input), style = GlassTheme.typography.label, color = GlassTheme.colors.content)
        Spacer(Modifier.height(6.dp))
        GlassTextField(text, { text = it }, suffix = "mm")
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            GlassButton(stringResource(R.string.action_cancel), onCancel, modifier = Modifier.weight(1f))
            GlassButton(stringResource(R.string.action_apply), {
                onConfirm(text.trim().replace(',', '.').toDoubleOrNull() ?: 0.0)
            }, style = GlassButtonStyle.Accent, modifier = Modifier.weight(1f))
        }
    }
}

private fun Offset.toVec2() = Vec2(x, y)
