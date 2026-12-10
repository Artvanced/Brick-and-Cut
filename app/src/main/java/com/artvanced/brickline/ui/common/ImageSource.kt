package com.artvanced.brickline.ui.common

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.artvanced.brickline.R
import com.artvanced.brickline.core.image.CameraCapture
import com.artvanced.brickline.ui.glass.GlassButtonStyle
import com.artvanced.brickline.ui.glass.GlassEmptyState
import com.artvanced.brickline.ui.glass.GlassButton
import com.artvanced.brickline.ui.glass.GlassIconButton
import com.artvanced.brickline.ui.glass.GlassIcons
import com.artvanced.brickline.ui.glass.GlassPill
import com.artvanced.brickline.ui.glass.glass
import kotlinx.coroutines.launch

/** Entry points for getting a photo: system Photo Picker (no storage permission) or CameraX. */
@Stable
class ImageSourceState internal constructor(
    private val launchPicker: () -> Unit,
    private val requestCamera: () -> Unit,
) {
    var cameraOpen by mutableStateOf(false)
        internal set
    var cameraDenied by mutableStateOf(false)
        internal set

    fun pickPhoto() = launchPicker()
    fun openCamera() = requestCamera()
    fun closeCamera() { cameraOpen = false; cameraDenied = false }
}

@Composable
fun rememberImageSource(onImage: (Uri) -> Unit): ImageSourceState {
    val context = LocalContext.current
    var state: ImageSourceState? = null
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onImage(uri)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        state?.cameraDenied = !granted
        state?.cameraOpen = true
    }
    val s = remember {
        ImageSourceState(
            launchPicker = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            requestCamera = {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                if (granted) {
                    state?.cameraDenied = false
                    state?.cameraOpen = true
                } else {
                    permission.launch(Manifest.permission.CAMERA)
                }
            },
        )
    }
    state = s
    return s
}

/** Full-screen camera, shown while [ImageSourceState.cameraOpen]. */
@Composable
fun CameraOverlay(state: ImageSourceState, onImage: (Uri) -> Unit, onError: (String) -> Unit) {
    if (!state.cameraOpen) return
    BackHandler { state.closeCamera() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val errorText = stringResource(R.string.error_camera)
    var busy by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (state.cameraDenied) {
            GlassEmptyState(
                title = stringResource(R.string.camera_permission_title),
                message = stringResource(R.string.camera_permission_message),
                icon = GlassIcons.Camera,
                modifier = Modifier.align(Alignment.Center),
            ) {
                GlassButton(stringResource(R.string.action_close), onClick = { state.closeCamera() })
            }
            return@Box
        }
        val camera = remember { CameraCapture(context) }
        DisposableEffect(lifecycleOwner) {
            camera.controller.bindToLifecycle(lifecycleOwner)
            onDispose { camera.controller.unbind() }
        }
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    controller = camera.controller
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        Row(
            Modifier
                .align(Alignment.TopStart)
                .safeDrawingPadding()
                .padding(16.dp),
        ) {
            GlassIconButton(GlassIcons.Close, stringResource(R.string.action_close), { state.closeCamera() })
        }
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(bottom = 36.dp, start = 24.dp, end = 24.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(GlassIcons.Photo, stringResource(R.string.source_gallery), {
                state.closeCamera(); state.pickPhoto()
            })
            // Shutter
            Box(
                Modifier
                    .size(84.dp)
                    .glass(GlassPill, elevation = 16.dp)
                    .padding(8.dp)
                    .clip(GlassPill)
                    .background(if (busy) Color.White.copy(alpha = 0.5f) else Color.White)
                    .border(2.dp, Color.Black.copy(alpha = 0.08f), GlassPill)
                    .clickable(remember { MutableInteractionSource() }, indication = null, enabled = !busy) {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        busy = true
                        scope.launch {
                            runCatching { camera.capture() }
                                .onSuccess { uri -> state.closeCamera(); onImage(uri) }
                                .onFailure { onError(errorText) }
                            busy = false
                        }
                    },
            )
            GlassIconButton(GlassIcons.FlipCamera, stringResource(R.string.camera_flip), { camera.toggleCamera() }, style = GlassButtonStyle.Glass)
        }
    }
}
