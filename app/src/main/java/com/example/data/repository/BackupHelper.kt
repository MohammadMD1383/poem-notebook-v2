package com.example.data.repository

import android.content.Context
import com.example.data.database.AppDatabase
import com.example.data.database.BlockEntity
import com.example.data.database.FolderEntity
import com.example.data.database.NoteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object BackupHelper {

    suspend fun exportToZip(context: Context, db: AppDatabase): File? = withContext(Dispatchers.IO) {
        try {
            val cacheDir = context.cacheDir
            val exportDir = File(cacheDir, "export_temp")
            if (exportDir.exists()) exportDir.deleteRecursively()
            exportDir.mkdirs()

            // 1. Fetch data from DB
            val folderDao = db.folderDao()
            val noteDao = db.noteDao()
            val blockDao = db.blockDao()

            // Read all records directly as they are list instances
            val subFolders = folderDao.getSubFoldersFlow(null) // we need simple list, wait let's use suspend queries!
            val allFolders = mutableListOf<FolderEntity>()
            // To fetch all folders, let's query subfolders of all parent hierarchies.
            // A simpler clean way is to access all directories.
            // Let's add a direct fetch method in DAO if needed, or query hierarchically.
            // Wait, we can fetch folders by traversing, but a simpler way is:
            // Since we don't have get all folders as list, we can write a quick query or traverse!
            // Wait, let's see. In Daos.kt we have:
            // Query getAllFoldersFlow(): Flow<List<FolderEntity>>
            // Since it's a flow, we can use flow .first() or just traverse subfolders!
            // Let's traverse recursively from root folders (parentId = null) which is extremely easy.
            
            val queue = ArrayDeque<Long?>()
            queue.add(null)
            while (queue.isNotEmpty()) {
                val currentParentId = queue.removeFirst()
                val subs = folderDao.getSubFolders(currentParentId)
                allFolders.addAll(subs)
                for (sub in subs) {
                    queue.add(sub.id)
                }
            }

            // Fetch all notes (we can fetch notes folder by folder, and root folder)
            val allNotes = mutableListOf<NoteEntity>()
            // Let's query all folders' notes + root notes
            val foldersWithRootId = listOf(null) + allFolders.map { it.id }
            for (fId in foldersWithRootId) {
                val notes = noteDao.getNotesInFolder(fId)
                allNotes.addAll(notes)
            }

            // Fetch all blocks for all notes
            val allBlocks = mutableListOf<BlockEntity>()
            for (note in allNotes) {
                val blocks = blockDao.getBlocksForNote(note.id)
                allBlocks.addAll(blocks)
            }

            // 2. Build JSON string
            val jsonRoot = JSONObject()
            
            val foldersArray = JSONArray()
            for (f in allFolders) {
                val fJson = JSONObject()
                fJson.put("id", f.id)
                fJson.put("name", f.name)
                fJson.put("parentId", f.parentId ?: JSONObject.NULL)
                fJson.put("createdAt", f.createdAt)
                fJson.put("updatedAt", f.updatedAt)
                foldersArray.put(fJson)
            }
            jsonRoot.put("folders", foldersArray)

            val notesArray = JSONArray()
            for (n in allNotes) {
                val nJson = JSONObject()
                nJson.put("id", n.id)
                nJson.put("title", n.title)
                nJson.put("folderId", n.folderId ?: JSONObject.NULL)
                nJson.put("tags", n.tags)
                nJson.put("createdAt", n.createdAt)
                nJson.put("updatedAt", n.updatedAt)
                notesArray.put(nJson)
            }
            jsonRoot.put("notes", notesArray)

            val blocksArray = JSONArray()
            for (b in allBlocks) {
                val bJson = JSONObject()
                bJson.put("id", b.id)
                bJson.put("noteId", b.noteId)
                bJson.put("type", b.type)
                bJson.put("content", b.content)
                bJson.put("orderIndex", b.orderIndex)
                bJson.put("isRtl", b.isRtl ?: JSONObject.NULL)
                bJson.put("meta", b.meta ?: JSONObject.NULL)
                blocksArray.put(bJson)
            }
            jsonRoot.put("blocks", blocksArray)

            // Write JSON to file
            val jsonFile = File(exportDir, "backup_data.json")
            jsonFile.writeText(jsonRoot.toString(2))

            // 3. Create media sub-folder in zip
            val mediaDir = File(context.filesDir, "media")
            val mediaFiles = mediaDir.listFiles() ?: emptyArray()

            // 4. Create ZIP output
            val zipFile = File(cacheDir, "poetry_backup_${System.currentTimeMillis()}.zip")
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                // Add json entry
                val jsonEntry = ZipEntry("backup_data.json")
                zos.putNextEntry(jsonEntry)
                FileInputStream(jsonFile).use { fis ->
                    fis.copyTo(zos)
                }
                zos.closeEntry()

                // Add media entries
                for (mf in mediaFiles) {
                    if (mf.isFile) {
                        val mediaEntry = ZipEntry("media/${mf.name}")
                        zos.putNextEntry(mediaEntry)
                        FileInputStream(mf).use { fis ->
                            fis.copyTo(zos)
                        }
                        zos.closeEntry()
                    }
                }
            }

            // Clean up exportDir
            exportDir.deleteRecursively()
            zipFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun importFromZip(context: Context, zipFile: File, db: AppDatabase): Boolean = withContext(Dispatchers.IO) {
        try {
            val cacheDir = context.cacheDir
            val importDir = File(cacheDir, "import_temp")
            if (importDir.exists()) importDir.deleteRecursively()
            importDir.mkdirs()

            // 1. Extract ZIP
            ZipInputStream(FileInputStream(zipFile)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val entryFile = File(importDir, entry.name)
                    if (entry.isDirectory) {
                        entryFile.mkdirs()
                    } else {
                        entryFile.parentFile?.mkdirs()
                        FileOutputStream(entryFile).use { fos ->
                            zis.copyTo(fos)
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            // 2. Read JSON
            val jsonFile = File(importDir, "backup_data.json")
            if (!jsonFile.exists()) return@withContext false

            val jsonContent = jsonFile.readText()
            val jsonRoot = JSONObject(jsonContent)

            val foldersArray = jsonRoot.getJSONArray("folders")
            val notesArray = jsonRoot.getJSONArray("notes")
            val blocksArray = jsonRoot.getJSONArray("blocks")

            // 3. Database operations - clear and override or insert with mapped IDs
            // To prevent constraint violations, we clean database or perform a full restore mapping
            // Clearing the local database and restoring the backup content matches what users expect for a full restore.
            db.clearAllTables()

            val folderDao = db.folderDao()
            val noteDao = db.noteDao()
            val blockDao = db.blockDao()

            // Insert folders
            // We write them with the exact specified folders list
            for (i in 0 until foldersArray.length()) {
                val fObj = foldersArray.getJSONObject(i)
                val id = fObj.getLong("id")
                val name = fObj.getString("name")
                val parentId = if (fObj.isNull("parentId")) null else fObj.getLong("parentId")
                val createdAt = fObj.getLong("createdAt")
                val updatedAt = fObj.getLong("updatedAt")

                folderDao.insertFolder(FolderEntity(id = id, name = name, parentId = parentId, createdAt = createdAt, updatedAt = updatedAt))
            }

            // Insert notes
            for (i in 0 until notesArray.length()) {
                val nObj = notesArray.getJSONObject(i)
                val id = nObj.getLong("id")
                val title = nObj.getString("title")
                val folderId = if (nObj.isNull("folderId")) null else nObj.getLong("folderId")
                val tags = nObj.optString("tags", "")
                val createdAt = nObj.getLong("createdAt")
                val updatedAt = nObj.getLong("updatedAt")

                noteDao.insertNote(NoteEntity(id = id, title = title, folderId = folderId, tags = tags, createdAt = createdAt, updatedAt = updatedAt))
            }

            // Insert blocks
            for (i in 0 until blocksArray.length()) {
                val bObj = blocksArray.getJSONObject(i)
                val id = bObj.getLong("id")
                val noteId = bObj.getLong("noteId")
                val type = bObj.getString("type")
                val content = bObj.getString("content")
                val orderIndex = bObj.getInt("orderIndex")
                val isRtl = if (bObj.isNull("isRtl")) null else bObj.getBoolean("isRtl")
                val meta = if (bObj.isNull("meta")) null else bObj.getString("meta")

                blockDao.insertBlock(BlockEntity(id = id, noteId = noteId, type = type, content = content, orderIndex = orderIndex, isRtl = isRtl, meta = meta))
            }

            // 4. Move media files to files/media folder
            val mediaDirSource = File(importDir, "media")
            if (mediaDirSource.exists() && mediaDirSource.isDirectory) {
                val destMediaDir = File(context.filesDir, "media")
                if (!destMediaDir.exists()) destMediaDir.mkdirs()

                val sourceFiles = mediaDirSource.listFiles() ?: emptyArray()
                for (sf in sourceFiles) {
                    val df = File(destMediaDir, sf.name)
                    sf.copyTo(df, overwrite = true)
                }
            }

            // Clean up imports
            importDir.deleteRecursively()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
