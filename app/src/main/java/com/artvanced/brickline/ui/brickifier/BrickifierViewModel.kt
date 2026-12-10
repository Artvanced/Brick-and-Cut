package com.artvanced.brickline.ui.brickifier

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.artvanced.brickline.AppContainer
import com.artvanced.brickline.core.image.CropRect
import com.artvanced.brickline.core.image.crop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BrickifierUiState(
    val original: Bitmap? = null,
    val cropRect: CropRect? = null,
    val image: Bitmap? = null,
    val cropping: Boolean = false,
    val loading: Boolean = false,
    val message: String? = null,
)

class BrickifierViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(BrickifierUiState())
    val state: StateFlow<BrickifierUiState> = _state.asStateFlow()

    fun loadImage(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            runCatching { container.imageLoader.load(uri) }
                .onSuccess { bmp -> _state.update { it.copy(original = bmp, cropRect = null, image = bmp, cropping = true, loading = false) } }
                .onFailure { _state.update { it.copy(loading = false, message = "error") } }
        }
    }

    fun startCrop() = _state.update { it.copy(cropping = it.original != null) }
    fun cancelCrop() = _state.update { it.copy(cropping = false) }

    fun applyCrop(rect: CropRect) {
        val src = _state.value.original ?: return
        viewModelScope.launch {
            val cropped = withContext(Dispatchers.Default) { src.crop(rect) }
            _state.update { it.copy(cropRect = rect, image = cropped, cropping = false) }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { BrickifierViewModel(container) }
        }
    }
}
