package ir.mmd.androidDev.poemNotebook.ui.utils

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

class TextDocument(val name: String, val text: String)

suspend fun readTextDocument(context: Context, uri: Uri): TextDocument? = withContext(Dispatchers.IO) {
    try {
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        text?.let { TextDocument(name.orEmpty(), it.removePrefix("\uFEFF")) }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

suspend fun copyToCache(context: Context, uri: Uri, name: String): File? = withContext(Dispatchers.IO) {
    val target = File(context.cacheDir, name)
    try {
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open the file")
        input.use { source -> target.outputStream().use { source.copyTo(it) } }
        target
    } catch (e: Exception) {
        e.printStackTrace()
        target.delete()
        null
    }
}

suspend fun writeDocument(context: Context, uri: Uri, source: File): Boolean = withContext(Dispatchers.IO) {
    try {
        // "wt" also empties an existing longer file, which would otherwise keep its old tail
        val output = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot write the file")
        output.use { target -> source.inputStream().use { it.copyTo(target) } }
        true
    } catch (e: Exception) {
        e.printStackTrace()
        false
    }
}

fun copyText(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("", text))
}

fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(intent, null))
}

/** Files handed to other apps live in one cache folder, the only one the FileProvider opens up. */
fun shareDir(context: Context): File = File(context.cacheDir, "share").apply { mkdirs() }

fun shareFile(context: Context, file: File, mimeType: String) {
    val uri = FileProvider.getUriForFile(context, "ir.mmd.androidDev.poemNotebook.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND)
        .setType(mimeType)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    intent.clipData = ClipData.newRawUri("", uri)
    context.startActivity(Intent.createChooser(intent, null))
}
