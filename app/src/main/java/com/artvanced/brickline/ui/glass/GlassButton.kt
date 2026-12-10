package com.artvanced.brickline.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Glass = own glass surface, Plain = subtle fill, Ghost = no surface (inside a glass toolbar). */
enum class GlassButtonStyle { Glass, Accent, Danger, Plain, Ghost }

/** Spring-scaled press feedback shared by all glass controls. */
@Composable
internal fun Modifier.pressScale(interaction: MutableInteractionSource, enabled: Boolean = true): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pressScale",
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

@Composable
private fun Modifier.buttonSurface(style: GlassButtonStyle, shape: androidx.compose.ui.graphics.Shape): Modifier {
    val colors = GlassTheme.colors
    return when (style) {
        GlassButtonStyle.Glass -> glass(shape, elevation = 10.dp)
        GlassButtonStyle.Accent -> this.clip(shape).background(colors.accent)
            .border(1.dp, Color.White.copy(alpha = 0.25f), shape)
        GlassButtonStyle.Danger -> this.clip(shape).background(colors.danger)
            .border(1.dp, Color.White.copy(alpha = 0.25f), shape)
        GlassButtonStyle.Plain -> this.clip(shape).background(colors.glassFill)
        GlassButtonStyle.Ghost -> this.clip(shape)
    }
}

@Composable
private fun contentColorFor(style: GlassButtonStyle): Color = when (style) {
    GlassButtonStyle.Glass, GlassButtonStyle.Plain, GlassButtonStyle.Ghost -> GlassTheme.colors.content
    GlassButtonStyle.Accent -> GlassTheme.colors.onAccent
    GlassButtonStyle.Danger -> Color.White
}

/** Pill-shaped glass button with optional icon and text. */
@Composable
fun GlassButton(
    text: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    style: GlassButtonStyle = GlassButtonStyle.Glass,
    enabled: Boolean = true,
    height: Dp = 48.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val content = contentColorFor(style)
    Box(
        modifier
            .pressScale(interaction, enabled)
            .defaultMinSize(minWidth = height, minHeight = height)
            .buttonSurface(style, GlassPill)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.4f)
            .padding(horizontal = if (text != null) 18.dp else 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (icon != null) Icon(icon, contentDescription = text, tint = content, modifier = Modifier.size(22.dp))
            if (text != null) {
                Text(text, style = GlassTheme.typography.label, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Round icon-only glass button. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: GlassButtonStyle = GlassButtonStyle.Glass,
    enabled: Boolean = true,
    selected: Boolean = false,
    size: Dp = 48.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val effectiveStyle = if (selected) GlassButtonStyle.Accent else style
    val tint by animateColorAsState(contentColorFor(effectiveStyle), label = "iconTint")
    Box(
        modifier
            .pressScale(interaction, enabled)
            .size(size)
            .buttonSurface(effectiveStyle, GlassPill)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.4f),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(size * 0.46f))
    }
}

/** Small selectable chip used inside sheets. */
@Composable
fun GlassChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = GlassTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(if (selected) colors.accent else colors.glassFill, label = "chipBg")
    val fg by animateColorAsState(if (selected) colors.onAccent else colors.content, label = "chipFg")
    Box(
        modifier
            .pressScale(interaction, enabled)
            .clip(GlassPill)
            .background(bg)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.4f)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = GlassTheme.typography.label, color = fg, maxLines = 1)
    }
}
