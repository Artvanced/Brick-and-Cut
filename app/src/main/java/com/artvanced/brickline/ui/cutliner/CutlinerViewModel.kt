package com.artvanced.brickline.ui.cutliner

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
    val contours: List<VectorContour> = emptyList(),
    val computing: Boolean = false,
    val message: UiMessage? = null,
)

@OptIn(FlowPreview::class)
class CutlinerViewModel(private val container: AppContainer) : ViewModel() {

    private val extractor = ContourExtractor()
    /** The extractor holds native Mats: never run two passes at once. */
    private val extractorLock = Mutex()
    private val image = MutableStateFlow<Bitmap?>(null)
    private val params = MutableStateFlow(CutParams())

    private val _state = MutableStateFlow(CutlinerUiState())
    val state: StateFlow<CutlinerUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(image, params) { img, p -> img to p }
                .debounce(150)
                .collectLatest { (img, p) ->
                    if (img == null) return@collectLatest
                    _state.update { it.copy(computing = true) }
                    val result = runCatching {
                        withContext(Dispatchers.Default) {
                            check(ContourExtractor.ensureOpenCv()) { "OpenCV" }
                            val ctx = coroutineContext
                            extractorLock.withLock { extractor.run(img, p) { ctx.ensureActive() } }
                        }
                    }
                    result.onSuccess { r ->
                        _state.update {
                            it.copy(
                                otsuThreshold = r.otsuThreshold,
                                usedThreshold = r.usedThreshold,
                                mono = r.mono,
                                contours = r.contours,
                                computing = false,
                                message = if (r.contours.isEmpty()) UiMessage(R.string.cut_no_contours) else it.message,
                            )
                        }
                    }.onFailure { e ->
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        _state.update { it.copy(computing = false, message = UiMessage(R.string.cut_opencv_failed)) }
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
                    _state.update {
                        it.copy(hasImage = true, original = bmp, cropRect = null, image = bmp, cropping = true,
                            loadingImage = false, contours = emptyList(), mono = null)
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
            _state.update { it.copy(cropRect = rect, image = cropped, cropping = false) }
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
