package com.artvanced.brickline.ui.glass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val SheetSpring = spring<androidx.compose.ui.unit.IntSize>(
    dampingRatio = 0.82f,
    stiffness = Spring.StiffnessMediumLow,
)

/**
 * Collapsible glass bottom sheet living inside the layout (not a separate window, so the
 * backdrop blur keeps working). Collapsed it shows only its header; tap or swipe to expand.
 */
@Composable
fun GlassSheet(
    title: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    maxContentHeight: Dp = 420.dp,
    headerActions: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = GlassTheme.colors
    val chevron by animateFloatAsState(
        if (expanded) 0f else 180f,
        spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "chevron",
    )
    Column(modifier.fillMaxWidth().glass(GlassShapeLarge, elevation = 24.dp)) {
        val interaction = remember { MutableInteractionSource() }
        Column(
            Modifier
                .fillMaxWidth()
                .pointerInput(expanded) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            if (total > 40f && expanded) onExpandedChange(false)
                            if (total < -40f && !expanded) onExpandedChange(true)
                        },
                    ) { change, dy -> change.consume(); total += dy }
                }
                .clickable(interaction, indication = null) { onExpandedChange(!expanded) }
                .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = if (expanded) 4.dp else 12.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .padding(bottom = 6.dp)
                    .clip(GlassPill)
                    .background(colors.contentTertiary)
                    .size(width = 36.dp, height = 5.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = GlassTheme.typography.headline, color = colors.content)
                    if (subtitle != null) {
                        Text(subtitle, style = GlassTheme.typography.caption, color = colors.contentSecondary, maxLines = 2)
                    }
                }
                headerActions()
                Icon(
                    GlassIcons.ChevronDown,
                    contentDescription = null,
                    tint = colors.contentSecondary,
                    modifier = Modifier.padding(start = 4.dp).size(24.dp).rotate(chevron),
                )
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(SheetSpring) + fadeIn(),
            exit = shrinkVertically(SheetSpring) + fadeOut(),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxContentHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content,
            )
        }
    }
}

/** "Mehr" disclosure inside a sheet: hides the less important settings. */
@Composable
fun GlassDisclosure(
    title: String,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val colors = GlassTheme.colors
    val rotation by animateFloatAsState(if (open) 180f else 0f, spring(0.7f, Spring.StiffnessMediumLow), label = "disc")
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val interaction = remember { MutableInteractionSource() }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.glassFill)
                .clickable(interaction, indication = null) { open = !open }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(GlassIcons.More, null, tint = colors.contentSecondary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(title, style = GlassTheme.typography.label, color = colors.content, modifier = Modifier.weight(1f))
            Icon(GlassIcons.ChevronDown, null, tint = colors.contentSecondary, modifier = Modifier.size(20.dp).rotate(rotation))
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(SheetSpring) + fadeIn(),
            exit = shrinkVertically(SheetSpring) + fadeOut(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
        }
    }
}

/**
 * Full-width glass panel that springs up from the bottom over the content (palette, parts list,
 * export). Lives in the layout so the backdrop stays blurred.
 */
@Composable
fun GlassOverlayPanel(
    visible: Boolean,
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    androidx.activity.compose.BackHandler(enabled = visible, onBack = onClose)
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = androidx.compose.animation.slideInVertically(spring(0.8f, Spring.StiffnessMediumLow)) { it } + fadeIn(),
        exit = androidx.compose.animation.slideOutVertically(spring(1f, Spring.StiffnessMedium)) { it } + fadeOut(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .glass(GlassShapeLarge, elevation = 30.dp, tintBoost = 0.12f)
                .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = GlassTheme.typography.headline, color = GlassTheme.colors.content)
                    if (subtitle != null) {
                        Text(subtitle, style = GlassTheme.typography.caption, color = GlassTheme.colors.contentSecondary)
                    }
                }
                GlassIconButton(GlassIcons.Close, title, onClose, style = GlassButtonStyle.Plain, size = 38.dp)
            }
            Spacer(Modifier.size(10.dp))
            Column(Modifier.padding(end = 8.dp), content = content)
        }
    }
}
