package com.example.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object MTechFileExporter {

    const val ASSET_HTML_NAME = "mtech.html"
    private const val EXPORT_DIR = "exports"

    suspend fun copyAssetHtmlToUri(context: Context, destination: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(ASSET_HTML_NAME).use { input ->
                    context.contentResolver.openOutputStream(destination, "wt")?.use { output ->
                        input.copyTo(output)
                        output.flush()
                    } ?: error("Output stream unavailable")
                }
            }
        }

    suspend fun prepareAssetShareIntent(context: Context, chooserTitle: String): Result<Intent> =
        withContext(Dispatchers.IO) {
            runCatching {
                val target = exportFile(context, ASSET_HTML_NAME)
                context.assets.open(ASSET_HTML_NAME).use { input ->
                    target.outputStream().use { output ->
                        input.copyTo(output)
                        output.flush()
                    }
                }
                buildShareIntent(context, target, "text/html", chooserTitle)
            }
        }

    suspend fun prepareDataUrlShareIntent(
        context: Context,
        dataUrl: String,
        rawFileName: String,
        fallbackMime: String,
        chooserTitle: String
    ): Result<Intent> = withContext(Dispatchers.IO) {
        runCatching {
            val commaIndex = dataUrl.indexOf(',')
            require(commaIndex > 0) { "Invalid data URL" }
            val header = dataUrl.substring(5, commaIndex)
            val mimeType = header.substringBefore(';').ifBlank { fallbackMime }
            val isBase64 = header.contains(";base64", ignoreCase = true)
            val payload = dataUrl.substring(commaIndex + 1)
            val bytes = if (isBase64) {
                Base64.decode(payload, Base64.DEFAULT)
            } else {
                Uri.decode(payload).toByteArray(Charsets.UTF_8)
            }
            val safeName = sanitizeFileName(rawFileName, mimeType)
            val target = exportFile(context, safeName)
            target.writeBytes(bytes)
            buildShareIntent(context, target, mimeType, chooserTitle)
        }
    }

    private fun exportFile(context: Context, fileName: String): File {
        val dir = File(context.cacheDir, EXPORT_DIR)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, fileName)
    }

    private fun buildShareIntent(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String
    ): Intent {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, chooserTitle)
    }

    internal fun sanitizeFileName(raw: String, mimeType: String): String {
        val base = raw
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[^\\p{L}\\p{N}._-]"), "_")
            .trim('.', '_', ' ')
            .take(80)
        val ext = when {
            mimeType.contains("pdf", ignoreCase = true) -> ".pdf"
            mimeType.contains("html", ignoreCase = true) -> ".html"
            mimeType.contains("json", ignoreCase = true) -> ".json"
            else -> ""
        }
        val name = base.ifBlank { "mtech-export$ext" }
        return if (ext.isNotEmpty() && !name.lowercase().endsWith(ext)) "$name$ext" else name
    }
}
