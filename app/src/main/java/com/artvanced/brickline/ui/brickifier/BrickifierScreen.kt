package com.artvanced.brickline.ui.brickifier

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artvanced.brickline.R
import com.artvanced.brickline.ui.common.CameraOverlay
import com.artvanced.brickline.ui.common.CropAspect
import com.artvanced.brickline.ui.common.CropScreen
import com.artvanced.brickline.ui.common.rememberImageSource
import com.artvanced.brickline.ui.glass.GlassButton
import com.artvanced.brickline.ui.glass.GlassButtonStyle
import com.artvanced.brickline.ui.glass.GlassEmptyState
import com.artvanced.brickline.ui.glass.GlassIconButton
import com.artvanced.brickline.ui.glass.GlassIcons
import com.artvanced.brickline.ui.glass.LocalHazeState
import dev.chrisbanes.haze.hazeSource

@Composable
fun BrickifierScreen(vm: BrickifierViewModel, onImmersiveChange: (Boolean) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val source = rememberImageSource(vm::loadImage)
    LaunchedEffect(state.cropping, source.cameraOpen) { onImmersiveChange(state.cropping || source.cameraOpen) }
    val haze = LocalHazeState.current

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().then(if (haze != null) Modifier.hazeSource(haze) else Modifier)) {
            state.image?.let {
                Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
        }
        if (state.image == null) {
            GlassEmptyState(
                title = stringResource(R.string.brick_empty_title),
                message = stringResource(R.string.brick_empty_message),
                icon = GlassIcons.Brick,
                modifier = Modifier.align(Alignment.Center),
            ) {
                GlassButton(stringResource(R.string.source_gallery), source::pickPhoto, icon = GlassIcons.Photo, style = GlassButtonStyle.Accent)
                GlassButton(stringResource(R.string.source_camera), source::openCamera, icon = GlassIcons.Camera)
            }
        } else {
            Row(
                Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassIconButton(GlassIcons.Crop, stringResource(R.string.action_crop), vm::startCrop)
                GlassIconButton(GlassIcons.Photo, stringResource(R.string.action_new_image), source::pickPhoto)
                GlassIconButton(GlassIcons.Camera, stringResource(R.string.source_camera), source::openCamera)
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
        CameraOverlay(source, vm::loadImage, onError = {})
    }
}
