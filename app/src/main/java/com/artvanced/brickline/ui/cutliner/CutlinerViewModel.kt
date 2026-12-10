package com.artvanced.brickline.ui.cutliner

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
import com.artvanced.brickline.core.contour.ContourExtractor
import com.artvanced.brickline.core.contour.ContourSelection
import com.artvanced.brickline.core.contour.ContourSignature
import com.artvanced.brickline.core.contour.Vec2
import com.artvanced.brickline.export.ExportFormat
import com.artvanced.brickline.export.SvgExporter
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import com.artvanced.brickline.core.contour.CutParams
import com.artvanced.brickline.core.contour.VectorContour
import com.artvanced.brickline.core.image.CropRect
import com.artvanced.brickline.core.image.crop
import com.artvanced.brickline.ui.common.UiMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

enum class CutView { Original, Mono, Contours }

data class CutlinerUiState(
    val hasImage: Boolean = false,
    val original: Bitmap? = null,
    val cropRect: CropRect? = null,
    val cropping: Boolean = false,
    /** Cropped working image; all contour coordinates refer to it. */
    val image: Bitmap? = null,
    val loadingImage: Boolean = false,
    val params: CutParams = CutParams(),
    val otsuThreshold: Int = 128,
    val usedThreshold: Int = 128,
    val view: CutView = CutView.Mono,
    val mono: Bitmap? = null,
    /** Contours currently shown/exported (deleted ones filtered out). */
    val contours: List<VectorContour> = emptyList(),
    val computing: Boolean = false,
    val tool: CutTool = CutTool.Select,
    val selected: Set<Int> = emptySet(),
    val lasso: List<Vec2> = emptyList(),
    val scalePoints: List<Vec2> = emptyList(),
    val scaleDialog: Boolean = false,
    /** Millimetres per image pixel, null = no scale set. */
    val mmPerPx: Double? = null,
    val exporting: Boolean = false,
    val message: UiMessage? = null,
)

@OptIn(FlowPreview::class)
class CutlinerViewModel(private val container: AppContainer) : ViewModel() {

    private val extractor = container.contourEngineFactory()
    /** The extractor holds native Mats: never run two passes at once. */
    private val extractorLock = Mutex()
    private val image = MutableStateFlow<Bitmap?>(null)
    private val params = MutableStateFlow(CutParams())

    private val _state = MutableStateFlow(CutlinerUiState())
    val state: StateFlow<CutlinerUiState> = _state.asStateFlow()

    /** Raw result of the last pass, before deletions are applied. */
    private var rawContours: List<VectorContour> = emptyList()
    /** Deleted contours, recognised again after the parameters change. */
    private val deleted = ArrayList<ContourSignature>()

    private val _shareEvents = Channel<Intent>(Channel.BUFFERED)
    val shareEvents: Flow<Intent> = _shareEvents.receiveAsFlow()

    private fun visible(raw: List<VectorContour>) =
        if (deleted.isEmpty()) raw else raw.filter { c -> deleted.none { it.matches(c) } }

    init {
        viewModelScope.launch {
            combine(image, params) { img, p -> img to p }
                .debounce(150)
                .collectLatest { (img, p) ->
                    if (img == null) return@collectLatest
                    _state.update { it.copy(computing = true) }
                    val result = runCatching {
                        withContext(Dispatchers.Default) {
                            check(extractor.prepare()) { "OpenCV" }
                            val ctx = coroutineContext
                            extractorLock.withLock { extractor.run(img, p) { ctx.ensureActive() } }
                        }
                    }
                    result.onSuccess { r ->
                        rawContours = r.contours
                        val shown = visible(r.contours)
                        val ids = shown.map { c -> c.id }.toSet()
                        _state.update {
                            it.copy(
                                otsuThreshold = r.otsuThreshold,
                                usedThreshold = r.usedThreshold,
                                mono = r.mono,
                                contours = shown,
                                selected = it.selected intersect ids,
                                computing = false,
                                message = when {
                                    r.contours.isEmpty() -> UiMessage(R.string.cut_no_contours)
                                    r.truncated -> UiMessage(R.string.cut_truncated, listOf(ContourExtractor.MAX_CONTOURS))
                                    else -> it.message
                                },
                            )
                        }
                    }.onFailure { e ->
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        val msg = if (e is OutOfMemoryError) R.string.error_out_of_memory else R.string.cut_opencv_failed
                        _state.update { it.copy(computing = false, message = UiMessage(msg)) }
                    }
                }
        }
    }

    // --- Image -------------------------------------------------------------------------------

    fun loadImage(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(loadingImage = true) }
            runCatching { container.imageLoader.load(uri) }
                .onSuccess { bmp ->
                    deleted.clear()
                    rawContours = emptyList()
                    _state.update {
                        it.copy(hasImage = true, original = bmp, cropRect = null, image = bmp, cropping = true,
                            loadingImage = false, contours = emptyList(), mono = null, selected = emptySet(),
                            scalePoints = emptyList(), mmPerPx = null, lasso = emptyList())
                    }
                    params.update { it.copy(threshold = null) }
                    image.value = bmp
                }
                .onFailure { _state.update { it.copy(loadingImage = false, message = UiMessage(R.string.error_image_load)) } }
        }
    }

    fun startCrop() = _state.update { it.copy(cropping = it.original != null) }
    fun cancelCrop() = _state.update { it.copy(cropping = false) }

    fun applyCrop(rect: CropRect) {
        val src = _state.value.original ?: return
        viewModelScope.launch {
            val cropped = withContext(Dispatchers.Default) { src.crop(rect) }
            // Coordinates change with the crop; the mm/px scale stays valid (no resampling).
            deleted.clear()
            _state.update { it.copy(cropRect = rect, image = cropped, cropping = false, selected = emptySet(), scalePoints = emptyList()) }
            image.value = cropped
        }
    }

    // --- Parameters ----------------------------------------------------------------------------

    private fun setParams(transform: (CutParams) -> CutParams) {
        params.update(transform)
        _state.update { it.copy(params = params.value) }
    }

    fun setThreshold(t: Int) = setParams { it.copy(threshold = t.coerceIn(0, 255)) }
    fun autoThreshold() = setParams { it.copy(threshold = null) }
    fun setInvert(on: Boolean) = setParams { it.copy(invert = on) }
    fun setSmoothing(s: Int) = setParams { it.copy(smoothing = s.coerceIn(0, 7)) }
    fun setEpsilon(e: Float) = setParams { it.copy(epsilon = e.coerceIn(0.5f, 12f)) }
    fun setMinArea(a: Float) = setParams { it.copy(minArea = a.coerceAtLeast(0f)) }
    fun setLinesAndArcs(on: Boolean) = setParams { it.copy(linesAndArcs = on) }

    fun setView(v: CutView) = _state.update { it.copy(view = v) }

    // --- Editing ------------------------------------------------------------------------------

    fun setTool(tool: CutTool) = _state.update {
        it.copy(tool = tool, lasso = emptyList(), scalePoints = if (tool == CutTool.Scale) emptyList() else it.scalePoints)
    }

    /** Tap in image coordinates. Returns true if the selection changed (for haptics). */
    fun tapAt(p: Vec2, tolerancePx: Float): Boolean {
        val s = _state.value
        return when (s.tool) {
            CutTool.Scale -> {
                val pts = if (s.scalePoints.size >= 2) listOf(p) else s.scalePoints + p
                _state.update { it.copy(scalePoints = pts, scaleDialog = pts.size == 2) }
                true
            }
            else -> {
                val hit = ContourSelection.pick(s.contours, p, tolerancePx)
                val next = when {
                    hit == null -> emptySet()
                    hit.id in s.selected -> s.selected - hit.id
                    else -> s.selected + hit.id
                }
                _state.update { it.copy(selected = next) }
                next != s.selected
            }
        }
    }

    fun updateLasso(points: List<Vec2>) = _state.update { it.copy(lasso = points) }

    /** Selects all contours completely inside the lasso; returns how many were added. */
    fun finishLasso(points: List<Vec2>, minStepPx: Float): Int {
        val poly = ContourSelection.thinLasso(points, minStepPx)
        val hits = ContourSelection.lasso(_state.value.contours, poly).map { it.id }
        val before = _state.value.selected
        _state.update { it.copy(lasso = emptyList(), selected = it.selected + hits) }
        return (before + hits).size - before.size
    }

    fun clearSelection() = _state.update { it.copy(selected = emptySet()) }

    fun deleteSelected(): Int {
        val s = _state.value
        val gone = s.contours.filter { it.id in s.selected }
        if (gone.isEmpty()) return 0
        deleted += gone.map { it.signature() }
        _state.update {
            it.copy(
                contours = visible(rawContours),
                selected = emptySet(),
                message = UiMessage(R.string.cut_deleted, listOf(gone.size)),
            )
        }
        return gone.size
    }

    // --- Scale -------------------------------------------------------------------------------

    fun cancelScale() = _state.update { it.copy(scaleDialog = false, scalePoints = emptyList()) }

    /** Sets the scale from the two reference points and the real distance in mm. */
    fun confirmScale(mm: Double): Boolean {
        val pts = _state.value.scalePoints
        val distPx = if (pts.size == 2) pts[0].dist(pts[1]).toDouble() else 0.0
        if (mm <= 0 || distPx <= 0) {
            _state.update { it.copy(message = UiMessage(R.string.cut_scale_invalid)) }
            return false
        }
        _state.update { it.copy(mmPerPx = mm / distPx, scaleDialog = false, tool = CutTool.Select) }
        return true
    }

    // --- SVG export ----------------------------------------------------------------------------

    fun suggestedFileName(): String = container.exportFiles.suggestedName("umrisse", ExportFormat.SVG)

    private fun svg(): String? {
        val s = _state.value
        val img = s.image ?: return null
        return SvgExporter.export(s.contours, img.width, img.height, s.mmPerPx)
    }

    fun exportSvg(uri: Uri) {
        val text = svg() ?: return
        viewModelScope.launch {
            _state.update { it.copy(exporting = true) }
            val r = runCatching { container.exportFiles.writeTo(uri) { it.write(text.toByteArray(Charsets.UTF_8)) } }
            _state.update { it.copy(exporting = false, message = UiMessage(if (r.isSuccess) R.string.export_done else R.string.export_failed)) }
        }
    }

    fun shareSvg(chooserTitle: String) {
        val text = svg() ?: return
        viewModelScope.launch {
            _state.update { it.copy(exporting = true) }
            runCatching {
                container.exportFiles.writeForShare(suggestedFileName()) { it.write(text.toByteArray(Charsets.UTF_8)) }
            }.onSuccess { uri ->
                _state.update { it.copy(exporting = false) }
                _shareEvents.send(container.exportFiles.shareIntent(uri, ExportFormat.SVG.mime, chooserTitle))
            }.onFailure {
                _state.update { it.copy(exporting = false, message = UiMessage(R.string.export_failed)) }
            }
        }
    }

    fun showMessage(m: UiMessage) = _state.update { it.copy(message = m) }
    fun consumeMessage() = _state.update { it.copy(message = null) }

    override fun onCleared() {
        // viewModelScope is already cancelled here; release once a running pass has finished.
        kotlinx.coroutines.CoroutineScope(Dispatchers.Default).launch { extractorLock.withLock { extractor.release() } }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { CutlinerViewModel(container) }
        }
    }
}
