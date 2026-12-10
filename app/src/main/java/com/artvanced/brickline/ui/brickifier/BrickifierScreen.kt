package com.artvanced.brickline.ui.brickifier

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artvanced.brickline.R
import com.artvanced.brickline.core.color.PartType
import com.artvanced.brickline.core.mosaic.GridSpec
import com.artvanced.brickline.ui.TabBarClearance
import com.artvanced.brickline.ui.common.CameraOverlay
import com.artvanced.brickline.ui.common.CropAspect
import com.artvanced.brickline.ui.common.CropScreen
import com.artvanced.brickline.ui.common.ExportOption
import com.artvanced.brickline.ui.common.ExportPanelContent
import com.artvanced.brickline.ui.common.ShareEventsEffect
import com.artvanced.brickline.ui.common.rememberSaveDocument
import com.artvanced.brickline.export.ExportFormat
import com.artvanced.brickline.ui.common.UiMessage
import com.artvanced.brickline.ui.common.ZoomableImage
import com.artvanced.brickline.ui.common.rememberImageSource
import com.artvanced.brickline.ui.common.text
import com.artvanced.brickline.ui.glass.GlassButton
import com.artvanced.brickline.ui.glass.GlassButtonStyle
import com.artvanced.brickline.ui.glass.GlassDisclosure
import com.artvanced.brickline.ui.glass.GlassEmptyState
import com.artvanced.brickline.ui.glass.GlassIconButton
import com.artvanced.brickline.ui.glass.GlassIcons
import com.artvanced.brickline.ui.glass.GlassOverlayPanel
import com.artvanced.brickline.ui.glass.GlassPill
import com.artvanced.brickline.ui.glass.GlassSectionLabel
import com.artvanced.brickline.ui.glass.GlassSegmented
import com.artvanced.brickline.ui.glass.GlassSheet
import com.artvanced.brickline.ui.glass.GlassSlider
import com.artvanced.brickline.ui.glass.GlassStepper
import com.artvanced.brickline.ui.glass.GlassSwitch
import com.artvanced.brickline.ui.glass.GlassTheme
import com.artvanced.brickline.ui.glass.GlassToast
import com.artvanced.brickline.ui.glass.LocalHazeState
import com.artvanced.brickline.ui.glass.glass
import dev.chrisbanes.haze.hazeSource
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

private enum class BrickPanel { None, Palette, Parts, Export }

private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

@Composable
fun BrickifierScreen(vm: BrickifierViewModel, onImmersiveChange: (Boolean) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val source = rememberImageSource(vm::loadImage)
    var sheetExpanded by rememberSaveable { mutableStateOf(true) }
    var panel by rememberSaveable { mutableStateOf(BrickPanel.None) }
    LaunchedEffect(state.cropping, source.cameraOpen) { onImmersiveChange(state.cropping || source.cameraOpen) }
    val haze = LocalHazeState.current
    val colors = GlassTheme.colors
    val nf = remember { NumberFormat.getIntegerInstance(Locale.GERMANY) }
    val df = remember { NumberFormat.getNumberInstance(Locale.GERMANY).apply { maximumFractionDigits = 1 } }
    ShareEventsEffect(vm.shareEvents)
    val saveDocument = rememberSaveDocument(vm::exportTo)
    val shareTitle = stringResource(R.string.action_share)

    Box(Modifier.fillMaxSize()) {
        // ---- Content (blurred behind the glass) ----
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.canvas)
                .then(if (haze != null) Modifier.hazeSource(haze) else Modifier),
        ) {
            val preview = state.preview
            if (preview != null) {
                val image = remember(preview) { preview.asImageBitmap() }
                ZoomableImage(
                    image,
                    Modifier.fillMaxSize().statusBarsPadding().padding(bottom = 120.dp),
                    filterQuality = FilterQuality.Medium,
                    onTap = { sheetExpanded = false },
                )
            }
        }

        if (state.hasImage && !state.cropping && state.activeColors.isEmpty() && state.availableColors.isNotEmpty()) {
            GlassEmptyState(
                title = stringResource(R.string.brick_no_colors_title),
                message = stringResource(R.string.brick_no_colors_message),
                icon = GlassIcons.Palette,
                modifier = Modifier.align(Alignment.Center).padding(bottom = TabBarClearance + 80.dp),
            ) {
                GlassButton(stringResource(R.string.palette_title), { panel = BrickPanel.Palette }, icon = GlassIcons.Palette, style = GlassButtonStyle.Accent)
            }
        }

        if (!state.hasImage) {
            GlassEmptyState(
                title = stringResource(R.string.brick_empty_title),
                message = stringResource(R.string.brick_empty_message),
                icon = GlassIcons.Brick,
                modifier = Modifier.align(Alignment.Center).padding(bottom = TabBarClearance),
            ) {
                GlassButton(stringResource(R.string.source_gallery), source::pickPhoto, icon = GlassIcons.Photo, style = GlassButtonStyle.Accent)
                GlassButton(stringResource(R.string.source_camera), source::openCamera, icon = GlassIcons.Camera)
            }
        } else {
            // ---- Floating top toolbar ----
            Row(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .safeDrawingPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedVisibility(state.computing || state.loadingImage, enter = fadeIn(), exit = fadeOut()) {
                    Row(
                        Modifier.glass(GlassPill, elevation = 8.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(Modifier.size(16.dp), color = colors.accent, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.loading), style = GlassTheme.typography.label, color = colors.content)
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.glass(GlassPill, elevation = 12.dp).padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    GlassIconButton(GlassIcons.Crop, stringResource(R.string.action_crop), vm::startCrop, style = GlassButtonStyle.Ghost, size = 44.dp)
                    GlassIconButton(GlassIcons.Photo, stringResource(R.string.action_new_image), source::pickPhoto, style = GlassButtonStyle.Ghost, size = 44.dp)
                    GlassIconButton(GlassIcons.Camera, stringResource(R.string.source_camera), source::openCamera, style = GlassButtonStyle.Ghost, size = 44.dp)
                    GlassIconButton(
                        GlassIcons.List, stringResource(R.string.brick_parts_list),
                        { panel = if (panel == BrickPanel.Parts) BrickPanel.None else BrickPanel.Parts },
                        enabled = state.mosaic != null, selected = panel == BrickPanel.Parts, style = GlassButtonStyle.Ghost, size = 44.dp,
                    )
                    GlassIconButton(
                        GlassIcons.Share, stringResource(R.string.action_export),
                        { panel = if (panel == BrickPanel.Export) BrickPanel.None else BrickPanel.Export },
                        enabled = state.mosaic != null, selected = panel == BrickPanel.Export, style = GlassButtonStyle.Ghost, size = 44.dp,
                    )
                }
            }

            // ---- Settings sheet ----
            val s = state.settings
            val grid = s.grid
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, bottom = TabBarClearance)
                    .widthIn(max = 560.dp),
            ) {
                GlassSheet(
                    title = stringResource(R.string.brick_sheet_title),
                    subtitle = stringResource(
                        R.string.brick_summary, grid.width, grid.height,
                        df.format(grid.widthCm), df.format(grid.heightCm), nf.format(grid.partCount),
                    ),
                    expanded = sheetExpanded,
                    onExpandedChange = { sheetExpanded = it },
                ) {
                    BrickSettingsContent(state, vm, onOpenPalette = { panel = BrickPanel.Palette })
                }
            }
        }

        // ---- Overlay panels ----
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                .widthIn(max = 600.dp),
        ) {
            GlassOverlayPanel(
                visible = panel == BrickPanel.Palette,
                title = stringResource(R.string.palette_title),
                subtitle = stringResource(R.string.brick_palette_count, state.activeColors.size, state.availableColors.size),
                onClose = { panel = BrickPanel.None },
            ) {
                PalettePanelContent(
                    part = state.settings.partType,
                    available = state.availableColors,
                    isSelected = state.settings::isSelected,
                    includeDiscontinued = state.settings.includeDiscontinued,
                    onIncludeDiscontinued = vm::setIncludeDiscontinued,
                    onToggle = vm::toggleColor,
                    onAll = vm::selectAllColors,
                    onNone = vm::selectNoColors,
                    onSolid = vm::selectSolidOnly,
                )
            }
            val bom = state.mosaic?.billOfMaterials
            GlassOverlayPanel(
                visible = panel == BrickPanel.Parts && bom != null,
                title = stringResource(R.string.parts_title),
                onClose = { panel = BrickPanel.None },
            ) {
                if (bom != null) PartsListContent(bom)
            }
            GlassOverlayPanel(
                visible = panel == BrickPanel.Export && state.mosaic != null,
                title = stringResource(R.string.export_title),
                onClose = { panel = BrickPanel.None },
            ) {
                ExportPanelContent(
                    options = listOf(
                        ExportOption(ExportFormat.PNG, stringResource(R.string.export_png), GlassIcons.Photo),
                        ExportOption(ExportFormat.PNG_HIRES, stringResource(R.string.export_png_hires), GlassIcons.Brick),
                        ExportOption(ExportFormat.CSV, stringResource(R.string.export_csv), GlassIcons.List),
                        ExportOption(ExportFormat.PDF, stringResource(R.string.export_pdf), GlassIcons.Grid),
                    ),
                    busy = state.exporting,
                    onSave = { f -> saveDocument(f, vm.suggestedFileName(f)) },
                    onShare = { f -> vm.share(f, shareTitle) },
                )
            }
        }

        val original = state.original
        if (state.cropping && original != null) {
            val g = gcd(state.settings.grid.width, state.settings.grid.height).coerceAtLeast(1)
            CropScreen(
                bitmap = original,
                initial = state.cropRect,
                aspects = listOf(
                    CropAspect(
                        stringResource(R.string.crop_grid, state.settings.grid.width / g, state.settings.grid.height / g),
                        state.settings.grid.width.toFloat() / state.settings.grid.height,
                    ),
                    CropAspect(stringResource(R.string.crop_free), null),
                ),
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

@Composable
private fun BrickSettingsContent(state: BrickifierUiState, vm: BrickifierViewModel, onOpenPalette: () -> Unit) {
    val s = state.settings
    val grid = s.grid
    val colors = GlassTheme.colors
    val freeLabel = stringResource(R.string.brick_plate_free)

    GlassSectionLabel(stringResource(R.string.brick_plate_size))
    GlassSegmented(
        options = GridSpec.PRESETS + listOf<Int?>(null),
        selected = grid.plateSize,
        label = { it?.let { n -> "$n×$n" } ?: freeLabel },
        onSelect = vm::setPlateSize,
    )
    if (grid.plateSize != null) {
        GlassStepper(stringResource(R.string.brick_plates_x), grid.platesX, { vm.setPlates(it, grid.platesY) }, 1..GridSpec.MAX_PLATES,
            valueText = "${grid.platesX} · ${grid.width}")
        GlassStepper(stringResource(R.string.brick_plates_y), grid.platesY, { vm.setPlates(grid.platesX, it) }, 1..GridSpec.MAX_PLATES,
            valueText = "${grid.platesY} · ${grid.height}")
    } else {
        GlassSlider(
            stringResource(R.string.brick_width), grid.freeWidth.toFloat(),
            { vm.setFreeSize(it.roundToInt(), grid.freeHeight) },
            valueRange = GridSpec.MIN_FREE.toFloat()..GridSpec.MAX_FREE.toFloat(),
            valueText = grid.freeWidth.toString(),
        )
        GlassSlider(
            stringResource(R.string.brick_height), grid.freeHeight.toFloat(),
            { vm.setFreeSize(grid.freeWidth, it.roundToInt()) },
            valueRange = GridSpec.MIN_FREE.toFloat()..GridSpec.MAX_FREE.toFloat(),
            valueText = grid.freeHeight.toString(),
        )
    }

    GlassSectionLabel(stringResource(R.string.brick_part_type))
    val tile = stringResource(R.string.part_tile)
    val round = stringResource(R.string.part_round)
    GlassSegmented(
        options = PartType.entries,
        selected = s.partType,
        label = { if (it == PartType.TILE_SQUARE) "$tile · ${it.partNumber}" else "$round · ${it.partNumber}" },
        onSelect = vm::setPartType,
    )

    // Palette entry
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.glassFill)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onOpenPalette)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(GlassIcons.Palette, null, tint = colors.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.brick_palette), style = GlassTheme.typography.body, color = colors.content)
            Text(
                stringResource(R.string.brick_palette_count, state.activeColors.size, state.availableColors.size),
                style = GlassTheme.typography.caption, color = colors.contentSecondary,
            )
        }
        Box(Modifier.width(76.dp)) {
            state.activeColors.take(6).forEachIndexed { i, c ->
                ColorSwatch(c, size = 22.dp, round = true, modifier = Modifier.offset(x = (i * 10).dp))
            }
        }
        Icon(GlassIcons.ChevronDown, null, tint = colors.contentSecondary, modifier = Modifier.size(20.dp).offset(x = 2.dp))
    }

    val count = state.activeColors.size
    if (count > 2) {
        val all = s.maxColors <= 0 || s.maxColors >= count
        val current = if (all) count else s.maxColors
        GlassSlider(
            stringResource(R.string.brick_max_colors),
            current.toFloat(),
            { v -> val n = v.roundToInt(); vm.setMaxColors(if (n >= count) 0 else n) },
            valueRange = 2f..count.toFloat(),
            steps = (count - 3).coerceAtLeast(0),
            valueText = if (all) stringResource(R.string.brick_max_colors_all) else current.toString(),
        )
    }

    GlassDisclosure(stringResource(R.string.action_more)) {
        GlassSwitch(
            stringResource(R.string.brick_dither), s.dithering, vm::setDithering,
            description = stringResource(R.string.brick_dither_desc),
        )
        GlassSectionLabel(stringResource(R.string.brick_adjustments))
        AdjustSlider(stringResource(R.string.brick_brightness), s.adjustments.brightness, vm::setBrightness)
        AdjustSlider(stringResource(R.string.brick_contrast), s.adjustments.contrast, vm::setContrast)
        AdjustSlider(stringResource(R.string.brick_saturation), s.adjustments.saturation, vm::setSaturation)
    }
}

@Composable
private fun AdjustSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    val pct = (value * 100).roundToInt()
    GlassSlider(
        label, value,
        { v -> onChange(if (kotlin.math.abs(v) < 0.03f) 0f else v) },
        valueRange = -1f..1f,
        valueText = if (pct > 0) "+$pct %" else "$pct %",
    )
}
