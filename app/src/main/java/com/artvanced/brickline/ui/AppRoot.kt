package com.artvanced.brickline.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.artvanced.brickline.AppContainer
import com.artvanced.brickline.R
import com.artvanced.brickline.ui.brickifier.BrickifierScreen
import com.artvanced.brickline.ui.brickifier.BrickifierViewModel
import com.artvanced.brickline.ui.cutliner.CutlinerScreen
import com.artvanced.brickline.ui.cutliner.CutlinerViewModel
import com.artvanced.brickline.ui.glass.GlassIcons
import com.artvanced.brickline.ui.glass.GlassTab
import com.artvanced.brickline.ui.glass.GlassTabBar
import com.artvanced.brickline.ui.glass.GlassTheme
import com.artvanced.brickline.ui.glass.LocalHazeState
import dev.chrisbanes.haze.rememberHazeState

/** Bottom space screens keep free for the floating tab bar. */
val TabBarClearance = 84.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppRoot(container: AppContainer, initialTab: Int = 0) {
    var tab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var immersive by remember { mutableStateOf(false) }
    val hazeState = rememberHazeState()
    val brickVm: BrickifierViewModel = viewModel(factory = BrickifierViewModel.factory(container))
    val cutVm: CutlinerViewModel = viewModel(factory = CutlinerViewModel.factory(container))

    CompositionLocalProvider(LocalHazeState provides hazeState) {
        Box(Modifier.fillMaxSize().background(GlassTheme.colors.canvas)) {
            when (tab) {
                0 -> BrickifierScreen(brickVm, onImmersiveChange = { immersive = it })
                else -> CutlinerScreen(cutVm, onImmersiveChange = { immersive = it })
            }
            AnimatedVisibility(
                visible = !immersive && !WindowInsets.isImeVisible,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(spring(0.75f, Spring.StiffnessMediumLow)) { it * 2 } + fadeIn(),
                exit = slideOutVertically { it * 2 } + fadeOut(),
            ) {
                GlassTabBar(
                    tabs = listOf(
                        GlassTab(stringResource(R.string.tab_brickifier), GlassIcons.Brick),
                        GlassTab(stringResource(R.string.tab_cutliner), GlassIcons.Cut),
                    ),
                    selectedIndex = tab,
                    onSelect = { tab = it; immersive = false },
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 12.dp, start = 24.dp, end = 24.dp),
                )
            }
        }
    }
}
