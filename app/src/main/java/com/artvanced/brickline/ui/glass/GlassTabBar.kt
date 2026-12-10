package com.artvanced.brickline.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

data class GlassTab(val label: String, val icon: ImageVector)

/** Floating pill tab bar; the selection capsule glides between tabs with a spring. */
@Composable
fun GlassTabBar(
    tabs: List<GlassTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GlassTheme.colors
    val haptics = LocalHapticFeedback.current
    BoxWithConstraints(
        modifier
            .widthIn(max = 320.dp)
            .height(60.dp)
            .glass(GlassPill, elevation = 22.dp)
            .padding(5.dp),
    ) {
        val tabWidth = maxWidth / tabs.size
        val indicatorOffset by animateDpAsState(
            tabWidth * selectedIndex,
            spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
            label = "tabIndicator",
        )
        Box(
            Modifier
                .offset(x = indicatorOffset)
                .width(tabWidth)
                .fillMaxHeight()
                .clip(GlassPill)
                .background(colors.glassFill.copy(alpha = colors.glassFill.alpha * 1.8f)),
        )
        Row(Modifier.fillMaxSize()) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == selectedIndex
                val tint by animateColorAsState(
                    if (selected) colors.accent else colors.contentSecondary,
                    label = "tabTint",
                )
                val interaction = remember { MutableInteractionSource() }
                Row(
                    Modifier
                        .width(tabWidth)
                        .fillMaxHeight()
                        .pressScale(interaction)
                        .clip(GlassPill)
                        .semantics { this.selected = selected }
                        .clickable(interaction, indication = null, role = Role.Tab) {
                            if (!selected) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onSelect(index)
                            }
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                    Text(
                        tab.label,
                        style = GlassTheme.typography.label,
                        color = tint,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}
