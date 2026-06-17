package ir.mmd.androidDev.poemNotebook.data.repository

import android.content.Context
import ir.mmd.androidDev.poemNotebook.data.database.AppDatabase
import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import ir.mmd.androidDev.poemNotebook.data.database.FolderEntity
import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity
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

    private data class HtmlConversionResult(
        val markdown: String,
        val alignments: List<String?>
    )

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
                fJson.put("orderIndex", f.orderIndex)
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
                nJson.put("orderIndex", n.orderIndex)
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
                bJson.put("alignment", b.alignment ?: JSONObject.NULL)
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
                val orderIndex = fObj.optInt("orderIndex", 0)
                val createdAt = fObj.getLong("createdAt")
                val updatedAt = fObj.getLong("updatedAt")

                folderDao.insertFolder(FolderEntity(id = id, name = name, parentId = parentId, orderIndex = orderIndex, createdAt = createdAt, updatedAt = updatedAt))
            }

            // Insert notes
            for (i in 0 until notesArray.length()) {
                val nObj = notesArray.getJSONObject(i)
                val id = nObj.getLong("id")
                val title = nObj.getString("title")
                val folderId = if (nObj.isNull("folderId")) null else nObj.getLong("folderId")
                val orderIndex = nObj.optInt("orderIndex", 0)
                val tags = nObj.optString("tags", "")
                val createdAt = nObj.getLong("createdAt")
                val updatedAt = nObj.getLong("updatedAt")

                noteDao.insertNote(NoteEntity(id = id, title = title, folderId = folderId, orderIndex = orderIndex, tags = tags, createdAt = createdAt, updatedAt = updatedAt))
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
                val alignment = if (bObj.isNull("alignment")) null else bObj.getString("alignment")

                blockDao.insertBlock(BlockEntity(id = id, noteId = noteId, type = type, content = content, orderIndex = orderIndex, isRtl = isRtl, meta = meta, alignment = alignment))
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

    suspend fun importFromOldVersion(context: Context, zipFile: File, db: AppDatabase): Boolean = withContext(Dispatchers.IO) {
        try {
            val cacheDir = context.cacheDir
            val importDir = File(cacheDir, "import_old_temp")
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

            // Determine content root directory
            val contentRoot = File(importDir, "content-root")
            val rootDir = if (contentRoot.exists() && contentRoot.isDirectory) contentRoot else importDir

            // 2. Clear current database tables
            db.clearAllTables()

            // 3. Initiate recursive import
            val prefixRegex = Regex("^(([0-9]+\\.)|([a-z]+\\.))")
            importSubFolder(rootDir, null, db, prefixRegex)

            // Clean up extraction temp dir
            importDir.deleteRecursively()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private suspend fun importSubFolder(
        directory: File,
        parentFolderId: Long?,
        db: AppDatabase,
        prefixRegex: Regex
    ) {
        val folderDao = db.folderDao()
        val noteDao = db.noteDao()
        val blockDao = db.blockDao()

        val files = directory.listFiles() ?: return

        // Extract and decode custom order for sorting
        fun getSortValue(file: File): Long {
            val name = file.name
            val match = prefixRegex.find(name) ?: return 0L
            val prefix = match.value.removeSuffix(".")
            val num = prefix.toLongOrNull()
            if (num != null) return num
            
            if (prefix.all { it in 'a'..'z' }) {
                var result = 0L
                for (char in prefix) {
                    result = result * 26 + (char - 'a')
                }
                return result
            }
            return 0L
        }

        val sortedFiles = files.sortedWith(compareBy({ getSortValue(it) }, { it.name }))

        for ((idx, file) in sortedFiles.withIndex()) {
            if (file.isDirectory) {
                // It's a directory (Folder)
                val originalName = file.name
                val cleanName = originalName.replace(prefixRegex, "")
                if (cleanName.isBlank()) continue

                val folderId = folderDao.insertFolder(FolderEntity(
                    name = cleanName,
                    parentId = parentFolderId,
                    orderIndex = idx,
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                ))

                importSubFolder(file, folderId, db, prefixRegex)
            } else {
                // It's a file (Note)
                val originalName = file.name
                // Skip setting files
                if (originalName == "AppSettings.json" || originalName == "CustomTheme.json") {
                    continue
                }
                val cleanTitle = originalName.replace(prefixRegex, "")
                if (cleanTitle.isBlank()) continue

                val htmlContent = try {
                    file.readText(Charsets.UTF_8)
                } catch (_: Exception) {
                    ""
                }

                // Convert HTML from rich editor to Markdown
                val conversionResult = convertHtmlToMarkdown(htmlContent)

                // Parse standard markdown into styled Blocks
                val blocks = parseMarkdownToBlocksForNote(conversionResult.markdown, conversionResult.alignments)

                // Save Note
                val noteId = noteDao.insertNote(NoteEntity(
                    title = cleanTitle,
                    folderId = parentFolderId,
                    orderIndex = idx,
                    tags = "",
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                ))

                // Save Blocks
                val blocksWithNoteId = blocks.map { b ->
                    b.copy(noteId = noteId)
                }
                blockDao.insertBlocks(blocksWithNoteId)
            }
        }
    }

    private fun extractAlignmentsFromHtml(html: String): List<String?> {
        val alignments = mutableListOf<String?>()
        val blockTagRegex = Regex(
            """<(div|p|h[1-6]|blockquote|li)(\s[^>]*)?/?>""",
            RegexOption.IGNORE_CASE
        )
        val styleAlignRegex = Regex(
            """text-align\s*:\s*(center|left|right)""",
            RegexOption.IGNORE_CASE
        )

        for (match in blockTagRegex.findAll(html)) {
            val attributes = match.groups[2]?.value ?: ""
            val alignment = styleAlignRegex.find(attributes)?.groups?.get(1)?.value?.uppercase()
            alignments.add(alignment)
        }
        return alignments
    }

    private fun convertHtmlToMarkdown(htmlInput: String): HtmlConversionResult {
        val alignments = extractAlignmentsFromHtml(htmlInput)
        var html = htmlInput

        // Decode common HTML entities
        html = html.replace("&nbsp;", " ")
        html = html.replace("&amp;", "&")
        html = html.replace("&lt;", "<")
        html = html.replace("&gt;", ">")
        html = html.replace("&quot;", "\"")
        html = html.replace("&#39;", "'")

        // Replace <hr> tags
        html = html.replace(Regex("<hr\\s*/?>", RegexOption.IGNORE_CASE), "\n---\n")

        // Parse `<ol>` blocks and convert their `<li>` inside to numbered Markdown
        val olRegex = Regex("<ol>(.*?)</ol>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        html = olRegex.replace(html) { match ->
            val inner = match.groups[1]?.value ?: ""
            inner.replace(Regex("<li>", RegexOption.IGNORE_CASE), "1. ")
                 .replace(Regex("</li>", RegexOption.IGNORE_CASE), "\n")
        }

        // Replace `<li>` inside `<ul>` or standalone with bullet points `* `
        html = html.replace(Regex("<li>", RegexOption.IGNORE_CASE), "* ")
        html = html.replace(Regex("</li>", RegexOption.IGNORE_CASE), "\n")
        html = html.replace(Regex("</?ul>", RegexOption.IGNORE_CASE), "")
        html = html.replace(Regex("</?ol>", RegexOption.IGNORE_CASE), "")

        // Convert Heading tags
        html = html.replace(Regex("<h1>(.*?)</h1>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "\n# $1\n")
        html = html.replace(Regex("<h2>(.*?)</h2>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "\n## $1\n")
        html = html.replace(Regex("<h3>(.*?)</h3>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "\n### $1\n")
        html = html.replace(Regex("<h4>(.*?)</h4>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "\n#### $1\n")
        html = html.replace(Regex("<h5>(.*?)</h5>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "\n##### $1\n")
        html = html.replace(Regex("<h6>(.*?)</h6>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "\n###### $1\n")

        // Convert Blockquotes
        html = html.replace(Regex("<blockquote>(.*?)</blockquote>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "\n> $1\n")

        // Convert Paragraphs and Divs
        html = html.replace(Regex("<p>(.*?)</p>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "\n$1\n")
        html = html.replace(Regex("<div[^>]*>(.*?)</div>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "\n$1\n")

        // Convert inline styles bold/italic
        html = html.replace(Regex("<strong>(.*?)</strong>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "**$1**")
        html = html.replace(Regex("<b>(.*?)</b>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "**$1**")
        html = html.replace(Regex("<em>(.*?)</em>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "*$1*")
        html = html.replace(Regex("<i>(.*?)</i>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "*$1*")
        html = html.replace(Regex("<u>(.*?)</u>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "$1")

        // Linebreaks
        html = html.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")

        // Clean any other tags remaining
        html = html.replace(Regex("<[^>]+>"), "")

        // Normalize spacing
        val finalLines = html.lines().map { it.trim() }.filter { it.isNotEmpty() }
        return HtmlConversionResult(
            markdown = finalLines.joinToString("\n"),
            alignments = alignments
        )
    }

    private fun parseMarkdownToBlocksForNote(md: String, alignments: List<String?> = emptyList()): List<BlockEntity> {
        val lines = md.lines()
        val blocks = mutableListOf<BlockEntity>()
        var inCode = false
        var codeContent = java.lang.StringBuilder()
        var codeLang = ""
        val paragraphBuffer = mutableListOf<String>()
        var alignmentIdx = 0

        fun nextAlignment(): String? {
            return if (alignmentIdx < alignments.size) alignments[alignmentIdx++] else null
        }

        fun flushParagraph() {
            if (paragraphBuffer.isNotEmpty()) {
                blocks.add(
                    BlockEntity(
                        noteId = 0,
                        type = "PARAGRAPH",
                        content = paragraphBuffer.joinToString("\n"),
                        orderIndex = blocks.size,
                        alignment = nextAlignment()
                    )
                )
                paragraphBuffer.clear()
            }
        }

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("```")) {
                flushParagraph()
                if (inCode) {
                    blocks.add(
                        BlockEntity(
                            noteId = 0,
                            type = "CODE",
                            content = codeContent.toString().trimEnd(),
                            orderIndex = blocks.size,
                            meta = codeLang
                        )
                    )
                    inCode = false
                    codeContent = java.lang.StringBuilder()
                    codeLang = ""
                } else {
                    inCode = true
                    codeLang = trimmed.substring(3).trim()
                }
                continue
            }

            if (inCode) {
                codeContent.append(line).append("\n")
                continue
            }

            if (trimmed.isEmpty()) {
                flushParagraph()
                continue
            }

            when {
                trimmed.startsWith("# ") -> {
                    flushParagraph()
                    blocks.add(BlockEntity(noteId = 0, type = "H1", content = trimmed.substring(2).trim(), orderIndex = blocks.size, alignment = nextAlignment()))
                }
                trimmed.startsWith("## ") -> {
                    flushParagraph()
                    blocks.add(BlockEntity(noteId = 0, type = "H2", content = trimmed.substring(3).trim(), orderIndex = blocks.size, alignment = nextAlignment()))
                }
                trimmed.startsWith("### ") -> {
                    flushParagraph()
                    blocks.add(BlockEntity(noteId = 0, type = "H3", content = trimmed.substring(4).trim(), orderIndex = blocks.size, alignment = nextAlignment()))
                }
                trimmed.startsWith("> ") -> {
                    flushParagraph()
                    blocks.add(BlockEntity(noteId = 0, type = "BLOCKQUOTE", content = trimmed.substring(2).trim(), orderIndex = blocks.size, alignment = nextAlignment()))
                }
                trimmed.startsWith("* ") || trimmed.startsWith("- ") -> {
                    flushParagraph()
                    blocks.add(BlockEntity(noteId = 0, type = "BULLET_LIST", content = trimmed.substring(2).trim(), orderIndex = blocks.size, alignment = nextAlignment()))
                }
                trimmed.firstOrNull()?.isDigit() == true && trimmed.contains(". ") -> {
                    flushParagraph()
                    val dotIdx = trimmed.indexOf(". ")
                    val num = trimmed.substring(0, dotIdx).trim()
                    val text = trimmed.substring(dotIdx + 2).trim()
                    blocks.add(BlockEntity(noteId = 0, type = "NUMBER_LIST", content = text, orderIndex = blocks.size, meta = num, alignment = nextAlignment()))
                }
                trimmed == "---" || trimmed == "***" -> {
                    flushParagraph()
                    blocks.add(BlockEntity(noteId = 0, type = "DIVIDER", content = "", orderIndex = blocks.size))
                }
                trimmed.startsWith("![") && trimmed.contains("](") && trimmed.endsWith(")") -> {
                    flushParagraph()
                    val capIdx = trimmed.indexOf("]")
                    val caption = trimmed.substring(2, capIdx)
                    val url = trimmed.substring(capIdx + 2, trimmed.length - 1)
                    blocks.add(BlockEntity(noteId = 0, type = "IMAGE", content = url, orderIndex = blocks.size, meta = caption))
                }
                else -> {
                    // Regular paragraph text — accumulate consecutive lines
                    paragraphBuffer.add(line)
                }
            }
        }

        flushParagraph()

        if (blocks.isEmpty()) {
            blocks.add(BlockEntity(noteId = 0, type = "PARAGRAPH", content = "", orderIndex = 0))
        }
        return blocks
    }
}
