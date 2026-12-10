package com.artvanced.brickline.ui.brickifier

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.artvanced.brickline.R
import com.artvanced.brickline.core.color.LegoColor
import com.artvanced.brickline.core.color.PartType
import com.artvanced.brickline.core.mosaic.BillOfMaterials
import com.artvanced.brickline.ui.glass.GlassChip
import com.artvanced.brickline.ui.glass.GlassIcons
import com.artvanced.brickline.ui.glass.GlassSegmented
import com.artvanced.brickline.ui.glass.GlassTheme
import java.text.NumberFormat
import java.util.Locale

private val SwatchShape = RoundedCornerShape(14.dp)

/** Colour swatch; transparent colours get a stripe pattern so they read as "see-through". */
@Composable
fun ColorSwatch(color: LegoColor, modifier: Modifier = Modifier, size: Dp = 52.dp, round: Boolean = false) {
    val c = Color(color.argb)
    val shape = if (round) RoundedCornerShape(50) else SwatchShape
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(c)
            .border(1.dp, GlassTheme.colors.content.copy(alpha = 0.12f), shape),
    ) {
        if (color.transparent || color.finish != "solid") {
            Canvas(Modifier.fillMaxSize()) {
                val stripe = if (c.luminance() > 0.5f) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.18f)
                var x = -this.size.height
                while (x < this.size.width) {
                    drawLine(stripe, Offset(x, this.size.height), Offset(x + this.size.height, 0f), 3.dp.toPx())
                    x += 9.dp.toPx()
                }
            }
        }
    }
}

@Composable
fun PalettePanelContent(
    part: PartType,
    available: List<LegoColor>,
    isSelected: (LegoColor) -> Boolean,
    includeDiscontinued: Boolean,
    onIncludeDiscontinued: (Boolean) -> Unit,
    onToggle: (LegoColor) -> Unit,
    onAll: () -> Unit,
    onNone: () -> Unit,
    onSolid: () -> Unit,
) {
    val colors = GlassTheme.colors
    val haptics = LocalHapticFeedback.current
    val filterCurrent = stringResource(R.string.palette_filter_current)
    val filterAll = stringResource(R.string.palette_filter_all)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassSegmented(
            options = listOf(false, true),
            selected = includeDiscontinued,
            label = { if (it) filterAll else filterCurrent },
            onSelect = onIncludeDiscontinued,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassChip(stringResource(R.string.palette_select_all), false, onAll)
            GlassChip(stringResource(R.string.palette_select_solid), false, onSolid)
            GlassChip(stringResource(R.string.palette_select_none), false, onNone)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(GlassIcons.Info, null, tint = colors.contentSecondary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.palette_hint), style = GlassTheme.typography.caption, color = colors.contentSecondary)
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(76.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(available, key = { it.rebrickableId }) { c ->
                val selected = isSelected(c)
                Column(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(remember { MutableInteractionSource() }, indication = null) {
                            haptics.performHapticFeedback(if (selected) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                            onToggle(c)
                        }
                        .padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.alpha(if (selected) 1f else 0.35f)) {
                        ColorSwatch(c, round = part == PartType.TILE_ROUND)
                        if (selected) {
                            val onColor = if (Color(c.argb).luminance() > 0.45f) Color.Black else Color.White
                            Icon(GlassIcons.Check, null, tint = onColor, modifier = Modifier.size(22.dp))
                        }
                    }
                    Text(
                        c.name,
                        style = GlassTheme.typography.caption,
                        color = if (selected) colors.content else colors.contentTertiary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp).height(32.dp),
                    )
                    if (!c.currentFor(part)) {
                        Text(
                            stringResource(R.string.palette_discontinued),
                            style = GlassTheme.typography.caption,
                            color = colors.selection,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PartsListContent(bom: BillOfMaterials) {
    val colors = GlassTheme.colors
    val nf = remember { NumberFormat.getIntegerInstance(Locale.GERMANY) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "${bom.partType.partNumber} · ${bom.partType.partName}",
            style = GlassTheme.typography.label,
            color = colors.contentSecondary,
        )
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(34.dp))
            Header(stringResource(R.string.parts_col_code), Modifier.width(40.dp))
            Header(stringResource(R.string.parts_col_color), Modifier.weight(1f))
            Header(stringResource(R.string.parts_col_bl), Modifier.width(40.dp), TextAlign.End)
            Header(stringResource(R.string.parts_col_rb), Modifier.width(44.dp), TextAlign.End)
            Header(stringResource(R.string.parts_col_count), Modifier.width(64.dp), TextAlign.End)
        }
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(bom.entries, key = { it.color.rebrickableId }) { e ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.glassFill)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ColorSwatch(e.color, size = 24.dp, round = bom.partType == PartType.TILE_ROUND)
                    Spacer(Modifier.width(10.dp))
                    Text(e.code, style = GlassTheme.typography.numeric, color = colors.content, modifier = Modifier.width(40.dp))
                    Text(e.color.name, style = GlassTheme.typography.label, color = colors.content, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(e.color.bricklinkId?.toString() ?: "–", style = GlassTheme.typography.numeric, color = colors.contentSecondary, modifier = Modifier.width(40.dp), textAlign = TextAlign.End)
                    Text(e.color.rebrickableId.toString(), style = GlassTheme.typography.numeric, color = colors.contentSecondary, modifier = Modifier.width(44.dp), textAlign = TextAlign.End)
                    Text(nf.format(e.count), style = GlassTheme.typography.numeric, color = colors.content, modifier = Modifier.width(64.dp), textAlign = TextAlign.End)
                }
            }
        }
        Text(
            stringResource(R.string.parts_total, nf.format(bom.total), bom.entries.size),
            style = GlassTheme.typography.label,
            color = colors.content,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun Header(text: String, modifier: Modifier, align: TextAlign = TextAlign.Start) {
    Text(text, style = GlassTheme.typography.caption, color = GlassTheme.colors.contentTertiary, modifier = modifier, textAlign = align)
}
