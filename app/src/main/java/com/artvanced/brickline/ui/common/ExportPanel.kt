package com.artvanced.brickline.ui.common

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.artvanced.brickline.R
import com.artvanced.brickline.export.ExportFormat
import com.artvanced.brickline.ui.glass.GlassButtonStyle
import com.artvanced.brickline.ui.glass.GlassIconButton
import com.artvanced.brickline.ui.glass.GlassIcons
import com.artvanced.brickline.ui.glass.GlassTheme
import kotlinx.coroutines.flow.Flow

data class ExportOption(val format: ExportFormat, val title: String, val icon: ImageVector)

/**
 * Returns a function that opens the system "save as" dialog (Storage Access Framework) for a
 * format and hands the chosen Uri to [onUri].
 */
@Composable
fun rememberSaveDocument(onUri: (ExportFormat, Uri) -> Unit): (ExportFormat, String) -> Unit {
    var pending by rememberSaveable { mutableStateOf<ExportFormat?>(null) }
    val callback: (Uri?) -> Unit = { uri -> val f = pending; if (uri != null && f != null) onUri(f, uri); pending = null }
    val png = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png"), callback)
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv"), callback)
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf"), callback)
    val svg = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/svg+xml"), callback)
    return { format, name ->
        pending = format
        when (format) {
            ExportFormat.PNG, ExportFormat.PNG_HIRES -> png.launch(name)
            ExportFormat.CSV -> csv.launch(name)
            ExportFormat.PDF -> pdf.launch(name)
            ExportFormat.SVG -> svg.launch(name)
        }
    }
}

/** Launches share chooser intents coming from a ViewModel. */
@Composable
fun ShareEventsEffect(events: Flow<Intent>) {
    val context = LocalContext.current
    LaunchedEffect(events) { events.collect { context.startActivity(it) } }
}

@Composable
fun ExportPanelContent(
    options: List<ExportOption>,
    busy: Boolean,
    onSave: (ExportFormat) -> Unit,
    onShare: (ExportFormat) -> Unit,
    note: String? = null,
) {
    val colors = GlassTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (note != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(GlassIcons.Info, null, tint = colors.selection, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(note, style = GlassTheme.typography.caption, color = colors.contentSecondary)
            }
        }
        options.forEach { o ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.glassFill)
                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(o.icon, null, tint = colors.accent, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Text(o.title, style = GlassTheme.typography.body, color = colors.content, modifier = Modifier.weight(1f))
                GlassIconButton(GlassIcons.Download, stringResource(R.string.action_save), { onSave(o.format) },
                    style = GlassButtonStyle.Ghost, enabled = !busy, size = 42.dp)
                GlassIconButton(GlassIcons.Share, stringResource(R.string.action_share), { onShare(o.format) },
                    style = GlassButtonStyle.Ghost, enabled = !busy, size = 42.dp)
            }
        }
        if (busy) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                CircularProgressIndicator(Modifier.size(16.dp), color = colors.accent, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.export_busy), style = GlassTheme.typography.label, color = colors.content)
            }
        }
    }
}
