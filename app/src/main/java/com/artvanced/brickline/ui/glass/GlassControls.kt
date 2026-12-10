package com.artvanced.brickline.ui.glass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** iOS-like segmented control with a sliding capsule. */
@Composable
fun <T> GlassSegmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GlassTheme.colors
    val haptics = LocalHapticFeedback.current
    val index = options.indexOf(selected).coerceAtLeast(0)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(GlassPill)
            .background(colors.glassFill)
            .padding(3.dp),
    ) {
        val w = maxWidth / options.size
        val x by animateDpAsState(w * index, spring(0.75f, Spring.StiffnessMediumLow), label = "seg")
        Box(
            Modifier
                .offset(x = x)
                .width(w)
                .fillMaxHeight()
                .shadow(3.dp, GlassPill, ambientColor = colors.shadow, spotColor = colors.shadow)
                .clip(GlassPill)
                .background(if (colors.isDark) Color.White.copy(alpha = 0.22f) else Color.White),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEach { option ->
                val interaction = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .width(w)
                        .fillMaxHeight()
                        .clickable(interaction, indication = null, role = Role.RadioButton) {
                            if (option != selected) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onSelect(option)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label(option), style = GlassTheme.typography.label, color = colors.content, maxLines = 1)
                }
            }
        }
    }
}

/** Labelled switch row. */
@Composable
fun GlassSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    val colors = GlassTheme.colors
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val track by animateColorAsState(if (checked) colors.accent else colors.glassFill.copy(alpha = colors.glassFill.alpha * 2f), label = "sw")
    val knobX by animateDpAsState(if (checked) 20.dp else 0.dp, spring(0.6f, Spring.StiffnessMedium), label = "swx")
    Row(
        modifier
            .fillMaxWidth()
            .clickable(interaction, indication = null, role = Role.Switch) {
                haptics.performHapticFeedback(if (checked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                onCheckedChange(!checked)
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = GlassTheme.typography.body, color = colors.content)
            if (description != null) Text(description, style = GlassTheme.typography.caption, color = colors.contentSecondary)
        }
        Box(
            Modifier
                .size(width = 51.dp, height = 31.dp)
                .clip(GlassPill)
                .background(track)
                .padding(2.dp),
        ) {
            Box(
                Modifier
                    .offset(x = knobX)
                    .size(27.dp)
                    .shadow(2.dp, GlassPill)
                    .clip(GlassPill)
                    .background(Color.White),
            )
        }
    }
}

/** − value + stepper. */
@Composable
fun GlassStepper(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    valueText: String = value.toString(),
    step: Int = 1,
) {
    val colors = GlassTheme.colors
    val haptics = LocalHapticFeedback.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = GlassTheme.typography.body, color = colors.content, modifier = Modifier.weight(1f))
        GlassIconButton(
            GlassIcons.Minus, "−", style = GlassButtonStyle.Plain, size = 34.dp,
            enabled = value - step >= range.first,
            onClick = { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); onValueChange((value - step).coerceIn(range)) },
        )
        Text(
            valueText,
            style = GlassTheme.typography.numeric,
            color = colors.content,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 48.dp).padding(horizontal = 6.dp),
        )
        GlassIconButton(
            GlassIcons.Plus, "+", style = GlassButtonStyle.Plain, size = 34.dp,
            enabled = value + step <= range.last,
            onClick = { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); onValueChange((value + step).coerceIn(range)) },
        )
    }
}

/** Small transient message floating at the top of the screen. */
@Composable
fun GlassToast(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(message) {
        if (message != null) {
            delay(3200)
            onDismiss()
        }
    }
    AnimatedVisibility(
        visible = message != null,
        modifier = modifier,
        enter = slideInVertically(spring(0.7f, Spring.StiffnessMediumLow)) { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
    ) {
        GlassPanel(shape = GlassShapeMedium, modifier = Modifier.widthIn(max = 420.dp).clickable { onDismiss() }) {
            Text(
                message.orEmpty(),
                style = GlassTheme.typography.label,
                color = GlassTheme.colors.content,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            )
        }
    }
}

/** Centered glass dialog drawn in the layout (keeps the backdrop blur). */
@Composable
fun GlassDialog(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.32f))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = true,
                enter = scaleIn(spring(0.7f, Spring.StiffnessMediumLow), initialScale = 0.9f),
                exit = scaleOut(),
            ) {
                Column(
                    Modifier
                        .padding(24.dp)
                        .widthIn(max = 400.dp)
                        .glass(GlassShapeLarge, elevation = 30.dp, tintBoost = 0.2f)
                        .clickable(remember { MutableInteractionSource() }, indication = null) {}
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(title, style = GlassTheme.typography.headline, color = GlassTheme.colors.content)
                    content()
                }
            }
        }
    }
}

/** Minimal glass text field for numeric input. */
@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    keyboardType: KeyboardType = KeyboardType.Decimal,
) {
    val colors = GlassTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.glassFill)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = GlassTheme.typography.body.copy(color = colors.content),
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.weight(1f),
        )
        if (suffix != null) {
            Spacer(Modifier.width(8.dp))
            Text(suffix, style = GlassTheme.typography.body, color = colors.contentSecondary)
        }
    }
}

/** Section caption inside sheets. */
@Composable
fun GlassSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = GlassTheme.typography.caption, color = GlassTheme.colors.contentTertiary, modifier = modifier)
}

/** Centered empty-state with icon, text and actions. */
@Composable
fun GlassEmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    actions: @Composable () -> Unit = {},
) {
    val colors = GlassTheme.colors
    Column(
        modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) {
            Box(Modifier.size(72.dp).glass(GlassPill, elevation = 12.dp), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = colors.accent, modifier = Modifier.size(34.dp))
            }
        }
        Text(title, style = GlassTheme.typography.title, color = colors.content, textAlign = TextAlign.Center)
        Text(message, style = GlassTheme.typography.body, color = colors.contentSecondary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { actions() }
    }
}
