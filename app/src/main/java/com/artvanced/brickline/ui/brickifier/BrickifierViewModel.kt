package com.artvanced.brickline.ui.brickifier

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.artvanced.brickline.AppContainer
import com.artvanced.brickline.R
import com.artvanced.brickline.core.color.LegoColor
import com.artvanced.brickline.core.color.Palette
import com.artvanced.brickline.core.color.PartType
import com.artvanced.brickline.core.image.CropRect
import com.artvanced.brickline.core.mosaic.GridSpec
import com.artvanced.brickline.core.mosaic.ImageAdjustments
import com.artvanced.brickline.core.mosaic.Mosaic
import com.artvanced.brickline.core.mosaic.MosaicEngine
import com.artvanced.brickline.core.mosaic.MosaicRenderer
import com.artvanced.brickline.core.mosaic.MosaicRequest
import com.artvanced.brickline.export.CsvExporter
import com.artvanced.brickline.export.ExportFormat
import com.artvanced.brickline.export.PngExporter
import com.artvanced.brickline.ui.common.UiMessage
import java.io.OutputStream
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** User settings of the Brickifier. */
data class BrickSettings(
    val grid: GridSpec = GridSpec(plateSize = 32, platesX = 2, platesY = 2),
    val partType: PartType = PartType.TILE_SQUARE,
    val includeDiscontinued: Boolean = false,
    /** Solid colours the user switched off. */
    val deselectedSolid: Set<Int> = emptySet(),
    /** Non-solid colours (trans, glitter, …) the user switched on. */
    val selectedSpecial: Set<Int> = emptySet(),
    /** 0 = all active colours. */
    val maxColors: Int = 0,
    val dithering: Boolean = false,
    val adjustments: ImageAdjustments = ImageAdjustments(),
) {
    fun isSelected(c: LegoColor): Boolean =
        if (c.isSolid) c.rebrickableId !in deselectedSolid else c.rebrickableId in selectedSpecial
}

class SourceImage(val bitmap: Bitmap, val pixels: IntArray, val crop: CropRect?)

data class BrickifierUiState(
    val hasImage: Boolean = false,
    val original: Bitmap? = null,
    val cropRect: CropRect? = null,
    val cropping: Boolean = false,
    val loadingImage: Boolean = false,
    val settings: BrickSettings = BrickSettings(),
    /** Colours the current part exists in (respecting the current/discontinued filter). */
    val availableColors: List<LegoColor> = emptyList(),
    val activeColors: List<LegoColor> = emptyList(),
    val mosaic: Mosaic? = null,
    val preview: Bitmap? = null,
    val computing: Boolean = false,
    val exporting: Boolean = false,
    val message: UiMessage? = null,
)

@OptIn(FlowPreview::class)
class BrickifierViewModel(private val container: AppContainer) : ViewModel() {

    private val engine = MosaicEngine()
    private val palette = MutableStateFlow<Palette?>(null)
    private val source = MutableStateFlow<SourceImage?>(null)
    private val settings = MutableStateFlow(BrickSettings())

    private val _state = MutableStateFlow(BrickifierUiState())
    val state: StateFlow<BrickifierUiState> = _state.asStateFlow()

    /** One-shot share intents for the screen to launch. */
    private val _shareEvents = Channel<Intent>(Channel.BUFFERED)
    val shareEvents: Flow<Intent> = _shareEvents.receiveAsFlow()

    init {
        viewModelScope.launch(Dispatchers.Default) {
            runCatching { container.paletteRepository.palette() }
                .onSuccess { palette.value = it }
                .onFailure { _state.update { it.copy(message = UiMessage(R.string.error_palette)) } }
        }
        // Palette-derived lists update immediately.
        viewModelScope.launch {
            combine(palette, settings) { p, s -> p to s }.collect { (p, s) ->
                val available = p?.forPart(s.partType, s.includeDiscontinued).orEmpty()
                _state.update {
                    it.copy(settings = s, availableColors = available, activeColors = available.filter(s::isSelected))
                }
            }
        }
        // Heavy work: debounced, latest wins, off the main thread.
        viewModelScope.launch {
            combine(palette, source, settings) { p, src, s -> Triple(p, src, s) }
                .debounce(150)
                .collectLatest { (p, src, s) ->
                    if (p == null || src == null) return@collectLatest
                    val active = p.forPart(s.partType, s.includeDiscontinued).filter(s::isSelected)
                    if (active.isEmpty()) {
                        _state.update { it.copy(mosaic = null, preview = null, computing = false) }
                        return@collectLatest
                    }
                    _state.update { it.copy(computing = true) }
                    val result = runCatching { withContext(Dispatchers.Default) {
                        val bmp = src.bitmap
                        val region = CropRect.centeredWithAspect(
                            src.crop ?: CropRect.full(bmp.width, bmp.height),
                            s.grid.width.toFloat() / s.grid.height,
                        )
                        val mosaic = engine.compute(
                            MosaicRequest(
                                pixels = src.pixels, srcWidth = bmp.width, srcHeight = bmp.height,
                                left = region.left, top = region.top, right = region.right, bottom = region.bottom,
                                grid = s.grid, partType = s.partType, colors = active,
                                maxColors = s.maxColors, dithering = s.dithering, adjustments = s.adjustments,
                            ),
                        )
                        val preview = MosaicRenderer.renderParts(mosaic, MosaicRenderer.cellSizeFor(mosaic, 2048, 2, 32))
                        mosaic to preview
                    } }
                    result.onSuccess { (mosaic, preview) ->
                        _state.update { it.copy(mosaic = mosaic, preview = preview, computing = false) }
                    }.onFailure { e ->
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        val msg = if (e is OutOfMemoryError) R.string.error_out_of_memory else R.string.error_mosaic
                        _state.update { it.copy(computing = false, message = UiMessage(msg)) }
                    }
                }
        }
    }

    // --- Image -------------------------------------------------------------------------------

    fun loadImage(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(loadingImage = true) }
            runCatching {
                val bmp = container.imageLoader.load(uri)
                withContext(Dispatchers.Default) {
                    val px = IntArray(bmp.width * bmp.height)
                    bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
                    SourceImage(bmp, px, null)
                }
            }.onSuccess { src ->
                source.value = src
                _state.update {
                    it.copy(hasImage = true, original = src.bitmap, cropRect = null, cropping = true, loadingImage = false)
                }
            }.onFailure {
                _state.update { it.copy(loadingImage = false, message = UiMessage(R.string.error_image_load)) }
            }
        }
    }

    fun startCrop() = _state.update { it.copy(cropping = it.original != null) }
    fun cancelCrop() = _state.update { it.copy(cropping = false) }

    fun applyCrop(rect: CropRect) {
        val src = source.value ?: return
        source.value = SourceImage(src.bitmap, src.pixels, rect)
        _state.update { it.copy(cropRect = rect, cropping = false) }
    }

    // --- Grid ---------------------------------------------------------------------------------

    fun setPlateSize(size: Int?) = settings.update { s ->
        val g = s.grid
        val newGrid = if (size == null) {
            g.copy(plateSize = null, freeWidth = g.width.coerceIn(GridSpec.MIN_FREE, GridSpec.MAX_FREE), freeHeight = g.height.coerceIn(GridSpec.MIN_FREE, GridSpec.MAX_FREE))
        } else {
            g.copy(plateSize = size)
        }
        s.copy(grid = newGrid)
    }

    fun setPlates(x: Int, y: Int) = settings.update {
        it.copy(grid = it.grid.copy(platesX = x.coerceIn(1, GridSpec.MAX_PLATES), platesY = y.coerceIn(1, GridSpec.MAX_PLATES)))
    }

    fun setFreeSize(w: Int, h: Int) = settings.update {
        it.copy(grid = it.grid.copy(freeWidth = w.coerceIn(GridSpec.MIN_FREE, GridSpec.MAX_FREE), freeHeight = h.coerceIn(GridSpec.MIN_FREE, GridSpec.MAX_FREE)))
    }

    fun setPartType(type: PartType) = settings.update { it.copy(partType = type) }

    // --- Palette ------------------------------------------------------------------------------

    fun setIncludeDiscontinued(include: Boolean) = settings.update { it.copy(includeDiscontinued = include) }

    fun toggleColor(c: LegoColor) {
        val s = settings.value
        val activeNow = _state.value.activeColors
        if (s.isSelected(c) && activeNow.size <= 1) {
            _state.update { it.copy(message = UiMessage(R.string.palette_too_few)) }
            return
        }
        settings.update {
            if (c.isSolid) {
                it.copy(deselectedSolid = it.deselectedSolid.toggle(c.rebrickableId))
            } else {
                it.copy(selectedSpecial = it.selectedSpecial.toggle(c.rebrickableId))
            }
        }
    }

    fun selectAllColors() = settings.update { s ->
        s.copy(deselectedSolid = emptySet(), selectedSpecial = _state.value.availableColors.filterNot { it.isSolid }.map { it.rebrickableId }.toSet())
    }

    fun selectSolidOnly() = settings.update { it.copy(deselectedSolid = emptySet(), selectedSpecial = emptySet()) }

    fun selectNoColors() = settings.update { s ->
        s.copy(deselectedSolid = _state.value.availableColors.filter { it.isSolid }.map { it.rebrickableId }.toSet(), selectedSpecial = emptySet())
    }

    fun setMaxColors(n: Int) = settings.update { it.copy(maxColors = n) }

    // --- Image adjustments ---------------------------------------------------------------------

    fun setDithering(on: Boolean) = settings.update { it.copy(dithering = on) }
    fun setBrightness(v: Float) = settings.update { it.copy(adjustments = it.adjustments.copy(brightness = v)) }
    fun setContrast(v: Float) = settings.update { it.copy(adjustments = it.adjustments.copy(contrast = v)) }
    fun setSaturation(v: Float) = settings.update { it.copy(adjustments = it.adjustments.copy(saturation = v)) }

    // --- Export ---------------------------------------------------------------------------------

    fun suggestedFileName(format: ExportFormat): String = container.exportFiles.suggestedName("mosaik", format)

    private fun writeExport(format: ExportFormat, m: Mosaic, out: OutputStream) {
        when (format) {
            ExportFormat.PNG -> PngExporter.writePreview(m, out)
            ExportFormat.PNG_HIRES -> PngExporter.writeHiRes(m, out)
            ExportFormat.CSV -> out.write(CsvExporter.toCsv(m.billOfMaterials).toByteArray(Charsets.UTF_8))
            ExportFormat.PDF -> container.pdfExporter.write(m, out)
            ExportFormat.SVG -> error("SVG gehört zum Cutliner")
        }
    }

    fun exportTo(format: ExportFormat, uri: Uri) {
        val m = _state.value.mosaic ?: return
        viewModelScope.launch {
            _state.update { it.copy(exporting = true) }
            val result = runCatching { container.exportFiles.writeTo(uri) { writeExport(format, m, it) } }
            _state.update {
                it.copy(exporting = false, message = UiMessage(if (result.isSuccess) R.string.export_done else R.string.export_failed))
            }
        }
    }

    fun share(format: ExportFormat, chooserTitle: String) {
        val m = _state.value.mosaic ?: return
        viewModelScope.launch {
            _state.update { it.copy(exporting = true) }
            runCatching {
                container.exportFiles.writeForShare(suggestedFileName(format)) { writeExport(format, m, it) }
            }.onSuccess { uri ->
                _state.update { it.copy(exporting = false) }
                _shareEvents.send(container.exportFiles.shareIntent(uri, format.mime, chooserTitle))
            }.onFailure {
                _state.update { it.copy(exporting = false, message = UiMessage(R.string.export_failed)) }
            }
        }
    }

    fun showMessage(message: UiMessage) = _state.update { it.copy(message = message) }
    fun consumeMessage() = _state.update { it.copy(message = null) }

    private fun Set<Int>.toggle(id: Int) = if (id in this) this - id else this + id

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { BrickifierViewModel(container) }
        }
    }
}
