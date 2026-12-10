package com.artvanced.brickline.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

enum class ExportFormat(val mime: String, val extension: String) {
    PNG("image/png", "png"),
    PNG_HIRES("image/png", "png"),
    CSV("text/csv", "csv"),
    PDF("application/pdf", "pdf"),
    SVG("image/svg+xml", "svg"),
}

/** Writes exports either to a SAF document or to a cache file that is shared via FileProvider. */
class ExportFiles(private val context: Context) {

    fun suggestedName(prefix: String, format: ExportFormat): String {
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
        val suffix = if (format == ExportFormat.PNG_HIRES) "-hires" else ""
        return "$prefix-$stamp$suffix.${format.extension}"
    }

    /** Writes into a document the user picked with ACTION_CREATE_DOCUMENT. */
    suspend fun writeTo(uri: Uri, writer: (OutputStream) -> Unit) = withContext(Dispatchers.IO) {
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: error("Ziel kann nicht geöffnet werden")
        out.buffered().use(writer)
    }

    /** Writes to the export cache and returns a content:// Uri for sharing. */
    suspend fun writeForShare(name: String, writer: (OutputStream) -> Unit): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, name)
        file.outputStream().buffered().use(writer)
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun shareIntent(uri: Uri, mime: String, title: String): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, title).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
