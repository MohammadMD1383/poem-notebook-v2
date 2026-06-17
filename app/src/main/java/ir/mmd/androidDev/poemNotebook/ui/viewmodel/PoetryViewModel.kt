package ir.mmd.androidDev.poemNotebook.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import java.util.Date
import java.util.Calendar
import java.util.Locale
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.core.content.edit
import ir.mmd.androidDev.poemNotebook.data.database.AppDatabase
import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import ir.mmd.androidDev.poemNotebook.data.database.FolderEntity
import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity
import ir.mmd.androidDev.poemNotebook.data.repository.BackupHelper
import ir.mmd.androidDev.poemNotebook.data.repository.PoetryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File
import org.json.JSONObject

class PoetryViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val repository = PoetryRepository(db)

    private val prefs = application.getSharedPreferences("poetry_prefs", Context.MODE_PRIVATE)

    // --- Global Configuration ---
    var isFarsi by mutableStateOf(true)
        private set
    var darkTheme by mutableStateOf(false)
        private set
    var languageSetting by mutableStateOf("auto")
        private set
    var dateFormatSetting by mutableStateOf("gregorian") // "gregorian" or "persian"
        private set

    fun setDateFormat(setting: String) {
        dateFormatSetting = setting
        prefs.edit { putString("date_format_setting", setting) }
    }

    fun formatNoteDate(timestamp: Long): String {
        val date = Date(timestamp)
        val cal = Calendar.getInstance()
        cal.time = date
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        
        val timeString = String.format(Locale.US, "%02d:%02d", hour, minute)
        
        return if (dateFormatSetting == "persian") {
            val (jy, jm, jd) = gregorianToJalali(year, month, day)
            String.format(Locale.US, "%04d/%02d/%02d %s", jy, jm, jd, timeString)
        } else {
            String.format(Locale.US, "%04d/%02d/%02d %s", year, month, day, timeString)
        }
    }

    private fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gDaysInMonth = intArrayOf(0, 31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        val gy2 = gy
        val isLeapGregorian = (gy2 % 4 == 0 && gy2 % 100 != 0) || (gy2 % 400 == 0)
        if (isLeapGregorian) {
            gDaysInMonth[2] = 29
        }

        var gDayNo = 0
        for (i in 1 until gm) {
            gDayNo += gDaysInMonth[i]
        }
        gDayNo += gd

        var jDayNo = gDayNo - 79
        var jy = gy2 - 621

        if (jDayNo <= 0) {
            val prevGyLeap = ((gy2 - 1) % 4 == 0 && (gy2 - 1) % 100 != 0) || ((gy2 - 1) % 400 == 0)
            jDayNo += if (prevGyLeap) 366 else 365
            jy--
        }

        var jm = 1
        for (i in 1..12) {
            val days = if (i <= 6) 31 else if (i <= 11) 30 else {
                val r = (jy - 474) % 2820
                val leapCode = (r + 474 + 38) * 682 % 2816
                val isLeapJalali = leapCode < 682
                if (isLeapJalali) 30 else 29
            }
            if (jDayNo <= days) {
                jm = i
                break
            }
            jDayNo -= days
        }
        val jd = jDayNo

        return Triple(jy, jm, jd)
    }

    private fun updateIsFarsi() {
        isFarsi = when (languageSetting) {
            "fa" -> true
            "en" -> false
            else -> {
                Locale.getDefault().language == "fa"
            }
        }
    }

    fun setLanguage(setting: String) {
        languageSetting = setting
        prefs.edit { putString("language_setting", setting) }
        updateIsFarsi()
    }

    private fun toggleLanguage() {
        val next = when (languageSetting) {
            "auto" -> "en"
            "en" -> "fa"
            else -> "auto"
        }
        setLanguage(next)
    }

    fun toggleTheme() {
        darkTheme = !darkTheme
        prefs.edit { putBoolean("dark_theme", darkTheme) }
    }

    // --- Exploration State ---
    var currentFolderId by mutableStateOf<Long?>(null)
        private set

    val folderStackByBreadcrumbs = mutableStateListOf<FolderEntity>()

    fun navigateIntoFolder(folder: FolderEntity) {
        currentFolderId = folder.id
        if (!folderStackByBreadcrumbs.any { it.id == folder.id }) {
            folderStackByBreadcrumbs.add(folder)
        }
        loadCurrentFolderContents()
    }

    fun navigateUp() {
        if (folderStackByBreadcrumbs.isNotEmpty()) {
            folderStackByBreadcrumbs.removeAt(folderStackByBreadcrumbs.lastIndex)
            currentFolderId = folderStackByBreadcrumbs.lastOrNull()?.id
        } else {
            currentFolderId = null
        }
        loadCurrentFolderContents()
    }

    fun navigateToBreadcrumbIndex(index: Int) {
        if (index == -1) {
            folderStackByBreadcrumbs.clear()
            currentFolderId = null
        } else if (index >= 0 && index < folderStackByBreadcrumbs.size) {
            while (folderStackByBreadcrumbs.size > index + 1) {
                folderStackByBreadcrumbs.removeAt(folderStackByBreadcrumbs.lastIndex)
            }
            currentFolderId = folderStackByBreadcrumbs.last().id
        }
        loadCurrentFolderContents()
    }

    // Current screen
    var activeScreen by mutableStateOf("explorer") // "explorer", "editor", "search", "settings"
        private set

    fun navigateToScreen(screen: String) {
        activeScreen = screen
    }

    // --- Flows for Explorer ---
    private val foldersFlow: StateFlow<List<FolderEntity>> =
        repository.getSubFoldersFlow(null) // Dynamic flow triggers later
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFoldersFlow: StateFlow<List<FolderEntity>> =
        repository.getAllFoldersFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTagsFlow: StateFlow<List<String>> =
        repository.getAllNotesFlow()
            .map { notes ->
                notes.flatMap { note ->
                    note.tags.split(",")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                }.distinct().sorted()
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // We can fetch folders and notes dynamically according to current parentId
    var currentFolders by mutableStateOf<List<FolderEntity>>(emptyList())
        private set
    var currentNotes by mutableStateOf<List<NoteEntity>>(emptyList())
        private set

    private var foldersJob: kotlinx.coroutines.Job? = null
    private var notesJob: kotlinx.coroutines.Job? = null

    fun loadCurrentFolderContents() {
        foldersJob?.cancel()
        notesJob?.cancel()
        foldersJob = viewModelScope.launch {
            repository.getSubFoldersFlow(currentFolderId).collect {
                currentFolders = it
            }
        }
        notesJob = viewModelScope.launch {
            repository.getNotesInFolderFlow(currentFolderId).collect {
                currentNotes = it
            }
        }
    }

    init {
        languageSetting = prefs.getString("language_setting", "auto") ?: "auto"
        updateIsFarsi()
        darkTheme = prefs.getBoolean("dark_theme", false)
        dateFormatSetting = prefs.getString("date_format_setting", "gregorian") ?: "gregorian"
        loadCurrentFolderContents()
    }

    fun changeActiveFolder(id: Long?) {
        currentFolderId = id
        // Reset breadcrumbs stack
        viewModelScope.launch {
            folderStackByBreadcrumbs.clear()
            var nextId = id
            val tempStack = mutableListOf<FolderEntity>()
            while (nextId != null) {
                val fObj = repository.getFolderById(nextId)
                if (fObj != null) {
                    tempStack.add(0, fObj)
                    nextId = fObj.parentId
                } else {
                    break
                }
            }
            folderStackByBreadcrumbs.addAll(tempStack)
            loadCurrentFolderContents()
        }
    }

    // --- Folder CRUD operations ---
    fun createFolder(name: String, parentId: Long? = currentFolderId) {
        viewModelScope.launch {
            repository.insertFolder(name, parentId)
        }
    }

    fun renameFolder(folderId: Long, newName: String) {
        viewModelScope.launch {
            repository.renameFolder(folderId, newName)
        }
    }

    fun deleteFolderCascade(folderId: Long) {
        viewModelScope.launch {
            repository.deleteFolderAndCascade(folderId)
        }
    }

    fun deleteFolderMoveContentsUp(folderId: Long) {
        viewModelScope.launch {
            repository.deleteFolderAndMoveContentsUp(folderId)
        }
    }

    // --- Note CRUD operations ---
    var activeNote by mutableStateOf<NoteEntity?>(null)
        private set
    var editorBlocks by mutableStateOf<List<BlockEntity>>(emptyList())
        private set
    var isRawMarkdownPreview by mutableStateOf(false)

    fun createNote(title: String) {
        viewModelScope.launch {
            val farsiTitle = title.ifBlank { "شعر بی‌نام" }
            val noteId = repository.insertNote(farsiTitle, currentFolderId)
            openNoteForEditing(noteId)
        }
    }

    fun renameNoteActive(newName: String) {
        val note = activeNote ?: return
        activeNote = note.copy(title = newName)
        viewModelScope.launch {
            repository.updateNoteTitle(note.id, newName)
        }
    }

    fun deleteNoteCascade(noteId: Long) {
        viewModelScope.launch {
            repository.deleteNoteAndCascade(noteId)
        }
    }

    fun duplicateNote(noteId: Long) {
        viewModelScope.launch {
            repository.duplicateNote(noteId)
        }
    }

    fun duplicateNoteToFolder(noteId: Long, targetFolderId: Long?) {
        viewModelScope.launch {
            repository.duplicateNoteToFolder(noteId, targetFolderId)
        }
    }

    fun moveNote(noteId: Long, targetFolderId: Long?) {
        viewModelScope.launch {
            repository.moveNoteToFolder(noteId, targetFolderId)
        }
    }

    fun updateNoteTags(tagsCsv: String) {
        val note = activeNote ?: return
        activeNote = note.copy(tags = tagsCsv)
        viewModelScope.launch {
            repository.updateNoteTags(note.id, tagsCsv)
        }
    }

    // --- Editor Blocks engine ---
    fun openNoteForEditing(noteId: Long) {
        isRawMarkdownPreview = false
        viewModelScope.launch {
            val note = repository.getNoteById(noteId)
            if (note != null) {
                activeNote = note
                val blocks = repository.getBlocksForNote(noteId)
                editorBlocks = blocks
            }
        }
        navigateToScreen("editor")
    }

    fun saveEditorBlocks() {
        val note = activeNote ?: return
        viewModelScope.launch {
            repository.saveBlocks(note.id, editorBlocks)
        }
    }

    fun addNewBlockAtEnd(type: String) {
        val note = activeNote ?: return
        val newBlock = BlockEntity(
            noteId = note.id,
            type = type,
            content = "",
            orderIndex = editorBlocks.size
        )
        editorBlocks = editorBlocks + newBlock
        saveEditorBlocks()
    }

    fun updateBlock(index: Int, block: BlockEntity) {
        val list = editorBlocks.toMutableList()
        if (index in list.indices) {
            list[index] = block
            editorBlocks = list
            saveEditorBlocks()
        }
    }

    fun deleteBlock(index: Int) {
        val list = editorBlocks.toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            editorBlocks = list
            saveEditorBlocks()
        }
    }

    fun moveBlockUp(index: Int) {
        if (index <= 0 || index >= editorBlocks.size) return
        val list = editorBlocks.toMutableList()
        val temp = list[index]
        list[index] = list[index - 1]
        list[index - 1] = temp
        editorBlocks = list
        saveEditorBlocks()
    }

    fun moveBlockDown(index: Int) {
        if (index < 0 || index >= editorBlocks.size - 1) return
        val list = editorBlocks.toMutableList()
        val temp = list[index]
        list[index] = list[index + 1]
        list[index + 1] = temp
        editorBlocks = list
        saveEditorBlocks()
    }

    // Import/Export helper methods
    fun getAsMarkdownString(): String {
        val note = activeNote ?: return ""
        val sb = java.lang.StringBuilder()
        sb.append("# ${note.title}\n\n")
        if (note.tags.isNotBlank()) {
            sb.append("**Tags**: ${note.tags}\n\n")
        }
        sb.append("---\n\n")
        for (b in editorBlocks) {
            when (b.type) {
                "H1" -> sb.append("# ${b.content}\n\n")
                "H2" -> sb.append("## ${b.content}\n\n")
                "H3" -> sb.append("### ${b.content}\n\n")
                "BULLET_LIST" -> sb.append("* ${b.content}\n\n")
                "NUMBER_LIST" -> {
                    val num = b.meta ?: "1"
                    sb.append("$num. ${b.content}\n\n")
                }
                "BLOCKQUOTE" -> sb.append("> ${b.content}\n\n")
                "CODE" -> {
                    val lang = b.meta ?: ""
                    sb.append("```$lang\n${b.content}\n```\n\n")
                }
                "TABLE" -> {
                    sb.append(formatTableToMarkdown(b.content))
                    sb.append("\n\n")
                }
                "DIVIDER" -> sb.append("---\n\n")
                "IMAGE" -> {
                    val caption = b.meta ?: ""
                    sb.append("![${caption}](${b.content})\n\n")
                }
                else -> sb.append("${b.content}\n\n") // Paragraph
            }
        }
        return sb.toString()
    }

    private fun formatTableToMarkdown(serialized: String): String {
        return try {
            val json = JSONObject(serialized)
            val rows = json.getJSONArray("cells")
            val sb = java.lang.StringBuilder()
            if (rows.length() == 0) return ""

            // Draw header row
            val firstRow = rows.getJSONArray(0)
            sb.append("|")
            for (c in 0 until firstRow.length()) {
                sb.append(" ${firstRow.getString(c)} |")
            }
            sb.append("\n|")
            @Suppress("UNUSED_VARIABLE")
            for (c in 0 until firstRow.length()) {
                sb.append(" --- |")
            }
            sb.append("\n")

            // Draw data rows
            for (r in 1 until rows.length()) {
                val rowCells = rows.getJSONArray(r)
                sb.append("|")
                for (c in 0 until rowCells.length()) {
                    sb.append(" ${rowCells.getString(c)} |")
                }
                sb.append("\n")
            }
            sb.toString()
        } catch (_: Exception) {
            "| Error | Rendering | Table |\n|---|---|---|\n| $serialized | | |"
        }
    }

    // Import a markdown document as Note
    private fun importMarkdownFromText(title: String, mdString: String) {
        viewModelScope.launch {
            val noteId = repository.insertNote(title, currentFolderId)
            val blocks = parseMarkdownToBlocks(mdString)
            repository.saveBlocks(noteId, blocks)
            openNoteForEditing(noteId)
        }
    }

    private fun parseMarkdownToBlocks(md: String): List<BlockEntity> {
        val lines = md.lines()
        val blocks = mutableListOf<BlockEntity>()
        var inCode = false
        var codeContent = java.lang.StringBuilder()
        var codeLang = ""
        val paragraphBuffer = mutableListOf<String>()

        fun flushParagraph() {
            if (paragraphBuffer.isNotEmpty()) {
                blocks.add(
                    BlockEntity(
                        noteId = 0,
                        type = "PARAGRAPH",
                        content = paragraphBuffer.joinToString("\n"),
                        orderIndex = blocks.size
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
                    blocks.add(BlockEntity(noteId = 0, type = "H1", content = trimmed.substring(2).trim(), orderIndex = blocks.size))
                }
                trimmed.startsWith("## ") -> {
                    flushParagraph()
                    blocks.add(BlockEntity(noteId = 0, type = "H2", content = trimmed.substring(3).trim(), orderIndex = blocks.size))
                }
                trimmed.startsWith("### ") -> {
                    flushParagraph()
                    blocks.add(BlockEntity(noteId = 0, type = "H3", content = trimmed.substring(4).trim(), orderIndex = blocks.size))
                }
                trimmed.startsWith("> ") -> {
                    flushParagraph()
                    blocks.add(BlockEntity(noteId = 0, type = "BLOCKQUOTE", content = trimmed.substring(2).trim(), orderIndex = blocks.size))
                }
                trimmed.startsWith("* ") || trimmed.startsWith("- ") -> {
                    flushParagraph()
                    blocks.add(BlockEntity(noteId = 0, type = "BULLET_LIST", content = trimmed.substring(2).trim(), orderIndex = blocks.size))
                }
                trimmed.firstOrNull()?.isDigit() == true && trimmed.contains(". ") -> {
                    flushParagraph()
                    val dotIdx = trimmed.indexOf(". ")
                    val num = trimmed.substring(0, dotIdx).trim()
                    val text = trimmed.substring(dotIdx + 2).trim()
                    blocks.add(BlockEntity(noteId = 0, type = "NUMBER_LIST", content = text, orderIndex = blocks.size, meta = num))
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

    // --- Search engine state ---
    var searchQuery by mutableStateOf("")
    var searchTagFilter by mutableStateOf("")
    var searchFolderFilter by mutableStateOf<Long?>(null)
    var searchTypeFilter by mutableStateOf("") // "ALL", "CODE", "TABLE", "IMAGE", "TEXT"
    var isRegexSearch by mutableStateOf(false)

    // Specific search scopes
    var searchInTitle by mutableStateOf(true)
    var searchInContent by mutableStateOf(true)
    var searchInCaptions by mutableStateOf(true)
    var searchInTags by mutableStateOf(true)

    var searchResults by mutableStateOf<List<SearchResultItem>>(emptyList())
        private set

    fun performSearch() {
        viewModelScope.launch {
            // Query all notes from DB
            db.noteDao().getAllNotesFlow().collect { list ->
                val filtered = list.filter { note ->
                    // Folder filter
                    if (searchFolderFilter != null && note.folderId != searchFolderFilter) return@filter false

                    // Tag filter (distinct from searchInTags, which is search QUERY targeting tags)
                    if (searchTagFilter.isNotBlank()) {
                        val noteTags = note.tags.split(",").map { it.trim().lowercase() }
                        if (!noteTags.contains(searchTagFilter.trim().lowercase())) return@filter false
                    }

                    // Query filtering
                    val blocksGroup = db.blockDao().getBlocksForNote(note.id)

                    // Block Type filter
                    if (searchTypeFilter.isNotBlank() && searchTypeFilter != "ALL") {
                        val hasType = blocksGroup.any { b ->
                            when (searchTypeFilter) {
                                "CODE" -> b.type == "CODE"
                                "TABLE" -> b.type == "TABLE"
                                "IMAGE" -> b.type == "IMAGE"
                                "TEXT" -> b.type in listOf("PARAGRAPH", "H1", "H2", "H3", "BLOCKQUOTE")
                                else -> true
                            }
                        }
                        if (!hasType) return@filter false
                    }

                    if (searchQuery.isBlank()) return@filter true

                    // Define helper for pattern verification (contains or regex match)
                    val matcher: (String) -> Boolean = { text ->
                        if (isRegexSearch) {
                            try {
                                val regex = searchQuery.toRegex(RegexOption.IGNORE_CASE)
                                regex.containsMatchIn(text)
                            } catch (_: Exception) {
                                text.contains(searchQuery, ignoreCase = true)
                            }
                        } else {
                            text.contains(searchQuery, ignoreCase = true)
                        }
                    }

                    val matchesTitle = searchInTitle && matcher(note.title)
                    val matchesTags = searchInTags && note.tags.split(",").any { matcher(it.trim()) }

                    val matchesBlocks = blocksGroup.any { b ->
                        when (b.type) {
                            "IMAGE" -> {
                                searchInCaptions && b.meta != null && matcher(b.meta)
                            }
                            else -> {
                                searchInContent && matcher(b.content)
                            }
                        }
                    }

                    matchesTitle || matchesTags || matchesBlocks
                }

                // Transform to search items containing snippets
                val resultItems = filtered.map { note ->
                    val blocksGroup = db.blockDao().getBlocksForNote(note.id)
                    var snippet = ""
                    var foundSnippetBlock = false

                    val matcher: (String) -> Boolean = { text ->
                        if (isRegexSearch) {
                            try {
                                val regex = searchQuery.toRegex(RegexOption.IGNORE_CASE)
                                regex.containsMatchIn(text)
                            } catch (_: Exception) {
                                text.contains(searchQuery, ignoreCase = true)
                            }
                        } else {
                            text.contains(searchQuery, ignoreCase = true)
                        }
                    }

                    // Look for matched block content to construct snippet
                    for (b in blocksGroup) {
                        var matchText = ""
                        var isMatch = false

                        if (b.type == "IMAGE") {
                            if (searchInCaptions && b.meta != null && matcher(b.meta)) {
                                matchText = b.meta ?: ""
                                isMatch = true
                            }
                        } else {
                            if (searchInContent && matcher(b.content)) {
                                matchText = b.content
                                isMatch = true
                            }
                        }

                        if (isMatch) {
                            if (searchQuery.isNotBlank() && matchText.contains(searchQuery, ignoreCase = true)) {
                                val idx = matchText.indexOf(searchQuery, ignoreCase = true)
                                val start = maxOf(0, idx - 40)
                                val end = minOf(matchText.length, idx + searchQuery.length + 40)
                                snippet = (if (start > 0) "..." else "") + matchText.substring(start, end) + (if (end < matchText.length) "..." else "")
                            } else if (searchQuery.isNotBlank() && isRegexSearch) {
                                try {
                                    val regex = searchQuery.toRegex(RegexOption.IGNORE_CASE)
                                    val matchResult = regex.find(matchText)
                                    if (matchResult != null) {
                                        val idx = matchResult.range.first
                                        val len = matchResult.value.length
                                        val start = maxOf(0, idx - 40)
                                        val end = minOf(matchText.length, idx + len + 40)
                                        snippet = (if (start > 0) "..." else "") + matchText.substring(start, end) + (if (end < matchText.length) "..." else "")
                                    } else {
                                        snippet = matchText.take(80)
                                    }
                                } catch (_: Exception) {
                                    snippet = matchText.take(80)
                                }
                            } else {
                                snippet = matchText.take(80)
                            }
                            foundSnippetBlock = true
                            break
                        }
                    }

                    // Fallback to tags or first block
                    if (!foundSnippetBlock) {
                        if (searchInTags && note.tags.split(",").any { matcher(it.trim()) }) {
                            val matchedTag = note.tags.split(",").find { matcher(it.trim()) }?.trim() ?: ""
                            snippet = if (isFarsi) "برچسب منطبق شده: $matchedTag" else "Matched tag: $matchedTag"
                        } else if (blocksGroup.isNotEmpty()) {
                            snippet = blocksGroup.first().content.take(80)
                        }
                    }

                    // Find folder breadcrumbs
                    val pathName = if (note.folderId != null) {
                        val folder = repository.getFolderById(note.folderId)
                        folder?.name ?: ""
                    } else {
                        ""
                    }

                    SearchResultItem(
                        note = note,
                        snippet = snippet,
                        parentFolderName = pathName
                    )
                }

                searchResults = resultItems
            }
        }
    }

    // --- Secret Prune All Data ---
    var settingsTapCount by mutableIntStateOf(0)
        private set
    var showPruneDialog by mutableStateOf(false)
        private set
    var pruneConfirmText by mutableStateOf("")
    private var lastSettingsTapTime by mutableLongStateOf(0L)

    fun onSettingsTitleTap() {
        val now = System.currentTimeMillis()
        if (now - lastSettingsTapTime > 2000) {
            settingsTapCount = 0
        }
        lastSettingsTapTime = now
        settingsTapCount++
        if (settingsTapCount >= 7) {
            settingsTapCount = 0
            showPruneDialog = true
        }
    }

    fun dismissPruneDialog() {
        showPruneDialog = false
        pruneConfirmText = ""
    }

    fun pruneAllData(onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                db.clearAllTables()
            }
            // Reset navigation state
            currentFolderId = null
            folderStackByBreadcrumbs.clear()
            activeNote = null
            editorBlocks = emptyList()
            activeScreen = "explorer"
            loadCurrentFolderContents()
            showPruneDialog = false
            pruneConfirmText = ""
            onComplete(true)
        }
    }

    // --- ZIP Archiving Exports / Imports ---
    var backupStatusMessage by mutableStateOf("")

    fun triggerExportBackup(context: Context, onComplete: (File?) -> Unit) {
        viewModelScope.launch {
            val zipFile = BackupHelper.exportToZip(context, db)
            backupStatusMessage = if (zipFile != null) {
                if (isFarsi) "نسخه فایل پشتیبان شعر شما آماده اشتراک‌گذاری شد!" else "ZIP file backup ready for sharing!"
            } else {
                if (isFarsi) "خرابی در صدور پشتیبان!" else "Failed to build backup archive."
            }
            onComplete(zipFile)
        }
    }

    fun triggerImportBackup(context: Context, zipFile: File, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = BackupHelper.importFromZip(context, zipFile, db)
            backupStatusMessage = if (success) {
                if (isFarsi) "نسخه اطلاعات با موفقیت بازنشانی شد!" else "All directory data restored successfully!"
            } else {
                if (isFarsi) "وارد کردن فایل پشتیبان با خطا مواجه شد!" else "Failed to import database archive."
            }
            if (success) {
                // Refresh all folders and content
                changeActiveFolder(null)
            }
            onComplete(success)
        }
    }

    fun triggerImportFromOldVersion(context: Context, zipFile: File, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = BackupHelper.importFromOldVersion(context, zipFile, db)
            backupStatusMessage = if (success) {
                if (isFarsi) "نسخه اطلاعات قدیمی با موفقیت وارد شد!" else "Old version directory restored successfully!"
            } else {
                if (isFarsi) "وارد کردن فایل قدیمی با خطا مواجه شد!" else "Failed to import old version database archive."
            }
            if (success) {
                // Refresh all folders and content
                changeActiveFolder(null)
            }
            onComplete(success)
        }
    }

    fun reorderItems(fromIndex: Int, toIndex: Int) {
        val mergedList = (currentFolders.map { ExplorerItem.Folder(it) } + currentNotes.map { ExplorerItem.Note(it) })
            .sortedBy { it.orderIndex }
            .toMutableList()

        if (fromIndex !in mergedList.indices || toIndex !in mergedList.indices) return

        // Swap elements in the list
        val movedItem = mergedList.removeAt(fromIndex)
        mergedList.add(toIndex, movedItem)

        // Assign new orderIndex values sequentially based on their index in the list
        val updatedFolders = mutableListOf<FolderEntity>()
        val updatedNotes = mutableListOf<NoteEntity>()

        mergedList.forEachIndexed { index, item ->
            when (item) {
                is ExplorerItem.Folder -> {
                    updatedFolders.add(item.folder.copy(orderIndex = index))
                }
                is ExplorerItem.Note -> {
                    updatedNotes.add(item.note.copy(orderIndex = index))
                }
            }
        }

        // Update local state immediately for optimistic UI
        currentFolders = updatedFolders
        currentNotes = updatedNotes

        viewModelScope.launch {
            repository.updateOrderIndices(updatedFolders, updatedNotes)
        }
    }
}

sealed interface ExplorerItem {
    val id: Long
    val orderIndex: Int
    val parentFolderId: Long?

    data class Folder(val folder: FolderEntity) : ExplorerItem {
        override val id: Long get() = folder.id
        override val orderIndex: Int get() = folder.orderIndex
        override val parentFolderId: Long? get() = folder.parentId
    }

    data class Note(val note: NoteEntity) : ExplorerItem {
        override val id: Long get() = note.id
        override val orderIndex: Int get() = note.orderIndex
        override val parentFolderId: Long? get() = note.folderId
    }
}

data class SearchResultItem(
    val note: NoteEntity,
    val snippet: String,
    val parentFolderName: String
)
