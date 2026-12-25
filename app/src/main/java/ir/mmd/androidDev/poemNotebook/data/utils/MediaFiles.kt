package ir.mmd.androidDev.poemNotebook.data.utils

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object MediaFiles {
    fun dir(context: Context): File = File(context.filesDir, "media")

    /**
     * Image blocks store an absolute path. After a restore on another device or user profile that path can
     * point elsewhere, so fall back to the same file name inside this install's media folder.
     */
    fun resolve(context: Context, stored: String): File? {
        if (stored.isBlank()) return null
        val direct = File(stored)
        if (direct.isFile) return direct
        return File(dir(context), direct.name).takeIf { it.isFile }
    }

    suspend fun importImage(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        val target = File(dir(context).apply { mkdirs() }, "img_${System.currentTimeMillis()}.jpg")
        try {
            val input = context.contentResolver.openInputStream(uri) ?: return@withContext null
            input.use { source -> target.outputStream().use { source.copyTo(it) } }
            target.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            target.delete()
            null
        }
    }
}
