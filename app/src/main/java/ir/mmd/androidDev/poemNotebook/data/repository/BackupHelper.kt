package ir.mmd.androidDev.poemNotebook.data.repository

import android.content.Context
import androidx.room.withTransaction
import ir.mmd.androidDev.poemNotebook.data.database.AppDatabase
import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import ir.mmd.androidDev.poemNotebook.data.database.FolderEntity
import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity
import ir.mmd.androidDev.poemNotebook.data.model.BlockType
import ir.mmd.androidDev.poemNotebook.data.utils.MediaFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class ImportMode {
    /** The archive takes the place of the current notebook. */
    REPLACE,

    /** The archive is added next to what is already there. */
    MERGE
}

/**
 * ZIP backup and restore. The archive layout is shared with every released version: keys may be added to
 * backup_data.json but never renamed or removed, and every added key has to be optional when reading.
 */
object BackupHelper {
    private const val DATA_FILE = "backup_data.json"

    private class Archive(
        val folders: List<FolderEntity>,
        val notes: List<NoteEntity>,
        val blocks: List<BlockEntity>,
        val media: List<File>
    )

    // --- Export ---

    suspend fun exportToZip(context: Context, db: AppDatabase): File? = withContext(Dispatchers.IO) {
        val zipFile = File(exportDir(context), "poetry_backup_${System.currentTimeMillis()}.zip")
        try {
            writeArchive(context, db, zipFile)
            zipFile
        } catch (e: Exception) {
            e.printStackTrace()
            zipFile.delete()
            null
        }
    }

    private fun exportDir(context: Context) = File(context.cacheDir, "export").apply {
        deleteRecursively()
        mkdirs()
    }

    /** The copy taken right before the last restore that replaced the notebook. */
    fun safetyCopy(context: Context): File = File(context.filesDir, "before_last_restore.zip")

    private suspend fun writeArchive(context: Context, db: AppDatabase, target: File) {
        val root = db.withTransaction {
            JSONObject()
                .put("folders", db.folderDao().getAllFolders().toJsonArray { f ->
                    put("id", f.id)
                    put("name", f.name)
                    put("parentId", f.parentId ?: JSONObject.NULL)
                    put("orderIndex", f.orderIndex)
                    put("createdAt", f.createdAt)
                    put("updatedAt", f.updatedAt)
                    putOpt("color", f.color)
                })
                .put("notes", db.noteDao().getAllNotesWithTrash().toJsonArray { n ->
                    put("id", n.id)
                    put("title", n.title)
                    put("folderId", n.folderId ?: JSONObject.NULL)
                    put("orderIndex", n.orderIndex)
                    put("tags", n.tags)
                    put("createdAt", n.createdAt)
                    put("updatedAt", n.updatedAt)
                    put("isPinned", n.isPinned)
                    put("isFavorite", n.isFavorite)
                    putOpt("deletedAt", n.deletedAt)
                })
                .put("blocks", db.blockDao().getAllBlocks().toJsonArray { b ->
                    put("id", b.id)
                    put("noteId", b.noteId)
                    put("type", b.type)
                    put("content", b.content)
                    put("orderIndex", b.orderIndex)
                    put("isRtl", b.isRtl ?: JSONObject.NULL)
                    put("meta", b.meta ?: JSONObject.NULL)
                    put("alignment", b.alignment ?: JSONObject.NULL)
                    putOpt("spans", b.spans)
                })
        }
        ZipOutputStream(target.outputStream().buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(DATA_FILE))
            zip.write(root.toString().toByteArray())
            zip.closeEntry()
            MediaFiles.dir(context).listFiles().orEmpty().filter { it.isFile }.forEach { file ->
                zip.putNextEntry(ZipEntry("media/${file.name}"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    private inline fun <T> List<T>.toJsonArray(fill: JSONObject.(T) -> Unit): JSONArray {
        val array = JSONArray()
        forEach { array.put(JSONObject().apply { fill(it) }) }
        return array
    }

    // --- Import ---

    suspend fun importFromZip(
        context: Context,
        zipFile: File,
        db: AppDatabase,
        mode: ImportMode = ImportMode.REPLACE
    ): Boolean = import(context, zipFile, db, mode, ::readBackup)

    suspend fun importFromOldVersion(
        context: Context,
        zipFile: File,
        db: AppDatabase,
        mode: ImportMode = ImportMode.MERGE
    ): Boolean = import(context, zipFile, db, mode, ::readOldVersion)

    /** The whole archive is read and checked first, so a broken file never costs the user anything. */
    private suspend fun import(
        context: Context,
        zipFile: File,
        db: AppDatabase,
        mode: ImportMode,
        read: (File) -> Archive
    ): Boolean = withContext(Dispatchers.IO) {
        val workDir = File(context.cacheDir, "import_temp")
        try {
            workDir.deleteRecursively()
            unzip(zipFile, workDir)
            val archive = read(workDir)

            if (mode == ImportMode.REPLACE && db.noteDao().getAllNotesWithTrash().isNotEmpty()) {
                val pending = File(context.cacheDir, "safety.zip")
                writeArchive(context, db, pending)
                pending.copyTo(safetyCopy(context), overwrite = true)
                pending.delete()
            }
            val mediaPaths = copyMedia(context, archive.media)
            store(db, archive, mediaPaths, mode)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        } finally {
            workDir.deleteRecursively()
        }
    }

    private fun unzip(zipFile: File, target: File) {
        target.mkdirs()
        val root = target.canonicalPath + File.separator
        ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                val file = File(target, entry.name)
                // An entry such as "../../x" would otherwise be written outside of the work folder
                if (!(file.canonicalPath + File.separator).startsWith(root)) throw IOException("Unsafe path in archive")
                if (entry.isDirectory) {
                    file.mkdirs()
                } else {
                    file.parentFile?.mkdirs()
                    file.outputStream().use { zip.copyTo(it) }
                }
            }
        }
    }

    private suspend fun store(db: AppDatabase, archive: Archive, mediaPaths: Map<String, String>, mode: ImportMode) =
        db.withTransaction {
            val folderDao = db.folderDao()
            val noteDao = db.noteDao()
            val keepIds = mode == ImportMode.REPLACE
            if (keepIds) {
                db.blockDao().deleteAll()
                noteDao.deleteAll()
                folderDao.deleteAll()
            }
            val offset = if (keepIds) 0 else folderDao.getMaxOrderIndex(null) + 1

            val folderIds = archive.folders.associate { f ->
                val order = if (f.parentId == null) f.orderIndex + offset else f.orderIndex
                f.id to folderDao.insertFolder(f.copy(id = if (keepIds) f.id else 0, parentId = null, orderIndex = order))
            }
            archive.folders.forEach { f ->
                val parent = f.parentId?.let { folderIds[it] } ?: return@forEach
                folderDao.setParent(folderIds.getValue(f.id), parent, f.orderIndex)
            }

            val noteIds = archive.notes.associate { n ->
                val folderId = n.folderId?.let { folderIds[it] }
                val order = if (folderId == null) n.orderIndex + offset else n.orderIndex
                n.id to noteDao.insertNote(n.copy(id = if (keepIds) n.id else 0, folderId = folderId, orderIndex = order))
            }

            db.blockDao().insertBlocks(archive.blocks.mapNotNull { b ->
                val noteId = noteIds[b.noteId] ?: return@mapNotNull null
                val content = if (b.type == BlockType.IMAGE) mediaPaths[File(b.content).name] ?: b.content else b.content
                b.copy(id = 0, noteId = noteId, content = content)
            })
        }

    /** Returns the new absolute path for each file name in the archive. */
    private fun copyMedia(context: Context, files: List<File>): Map<String, String> {
        if (files.isEmpty()) return emptyMap()
        val dir = MediaFiles.dir(context).apply { mkdirs() }
        return files.associate { source ->
            var target = File(dir, source.name)
            var n = 1
            while (target.exists() && !(target.length() == source.length() && target.readBytes().contentEquals(source.readBytes()))) {
                target = File(dir, "${source.nameWithoutExtension}_${n++}.${source.extension}")
            }
            if (!target.exists()) source.copyTo(target)
            source.name to target.absolutePath
        }
    }

    private fun readBackup(dir: File): Archive {
        val root = JSONObject(File(dir, DATA_FILE).readText())
        val now = System.currentTimeMillis()
        return Archive(
            folders = root.getJSONArray("folders").map { o ->
                FolderEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    parentId = o.longOrNull("parentId"),
                    orderIndex = o.optInt("orderIndex", 0),
                    createdAt = o.optLong("createdAt", now),
                    updatedAt = o.optLong("updatedAt", now),
                    color = o.longOrNull("color")?.toInt()
                )
            },
            notes = root.getJSONArray("notes").map { o ->
                NoteEntity(
                    id = o.getLong("id"),
                    title = o.getString("title"),
                    folderId = o.longOrNull("folderId"),
                    orderIndex = o.optInt("orderIndex", 0),
                    tags = o.stringOrNull("tags").orEmpty(),
                    createdAt = o.optLong("createdAt", now),
                    updatedAt = o.optLong("updatedAt", now),
                    isPinned = o.optBoolean("isPinned", false),
                    isFavorite = o.optBoolean("isFavorite", false),
                    deletedAt = o.longOrNull("deletedAt")
                )
            },
            blocks = root.getJSONArray("blocks").map { o ->
                BlockEntity(
                    noteId = o.getLong("noteId"),
                    type = o.getString("type"),
                    content = o.getString("content"),
                    orderIndex = o.getInt("orderIndex"),
                    isRtl = if (o.isNull("isRtl")) null else o.getBoolean("isRtl"),
                    meta = o.stringOrNull("meta"),
                    alignment = o.stringOrNull("alignment"),
                    spans = o.stringOrNull("spans")
                )
            },
            media = File(dir, "media").listFiles().orEmpty().filter { it.isFile }
        )
    }

    private inline fun <T> JSONArray.map(transform: (JSONObject) -> T): List<T> =
        (0 until length()).map { transform(getJSONObject(it)) }

    private fun JSONObject.longOrNull(key: String): Long? = if (isNull(key)) null else getLong(key)
    private fun JSONObject.stringOrNull(key: String): String? = if (isNull(key)) null else getString(key)

    // --- Lowh-e-Anvar (v1) ---

    private val orderPrefix = Regex("^(([0-9]+\\.)|([a-z]+\\.))")

    private fun readOldVersion(dir: File): Archive {
        // The user picked the wrong menu entry: this is a backup of the current app
        if (File(dir, DATA_FILE).isFile) return readBackup(dir)

        val folders = mutableListOf<FolderEntity>()
        val notes = mutableListOf<NoteEntity>()
        val blocks = mutableListOf<BlockEntity>()

        fun read(directory: File, parentId: Long?) {
            directory.listFiles().orEmpty()
                .sortedWith(compareBy({ sortValue(it.name) }, { it.name }))
                .forEachIndexed { index, file ->
                    val name = file.name.replace(orderPrefix, "")
                    if (name.isBlank() || file.name == "AppSettings.json" || file.name == "CustomTheme.json") return@forEachIndexed
                    if (file.isDirectory) {
                        val id = folders.size + 1L
                        folders += FolderEntity(id = id, name = name, parentId = parentId, orderIndex = index)
                        read(file, id)
                    } else {
                        val id = notes.size + 1L
                        notes += NoteEntity(id = id, title = name, folderId = parentId, orderIndex = index)
                        blocks += HtmlImporter.parse(file.readText()).map { it.copy(noteId = id) }
                    }
                }
        }

        read(File(dir, "content-root").takeIf { it.isDirectory } ?: dir, null)
        if (notes.isEmpty() && folders.isEmpty()) throw IOException("Nothing to import")
        return Archive(folders, notes, blocks, emptyList())
    }

    /** The old app ordered files by a number ("12.") or letter ("ab.") prefix. */
    private fun sortValue(name: String): Long {
        val prefix = orderPrefix.find(name)?.value?.removeSuffix(".") ?: return 0L
        return prefix.toLongOrNull() ?: prefix.fold(0L) { acc, c -> acc * 26 + (c - 'a') }
    }
}
