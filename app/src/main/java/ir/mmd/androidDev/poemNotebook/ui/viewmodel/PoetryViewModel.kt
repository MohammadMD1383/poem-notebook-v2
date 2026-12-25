package ir.mmd.androidDev.poemNotebook.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.mmd.androidDev.poemNotebook.data.database.AppDatabase
import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import ir.mmd.androidDev.poemNotebook.data.database.FolderEntity
import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity
import ir.mmd.androidDev.poemNotebook.data.model.BlockType
import ir.mmd.androidDev.poemNotebook.data.model.ExplorerItem
import ir.mmd.androidDev.poemNotebook.data.model.SearchResultItem
import ir.mmd.androidDev.poemNotebook.data.repository.BackupHelper
import ir.mmd.androidDev.poemNotebook.data.repository.ImportMode
import ir.mmd.androidDev.poemNotebook.data.repository.PoetryRepository
import ir.mmd.androidDev.poemNotebook.data.search.SearchEngine
import ir.mmd.androidDev.poemNotebook.data.search.SearchRequest
import ir.mmd.androidDev.poemNotebook.data.utils.DateUtils
import ir.mmd.androidDev.poemNotebook.data.utils.MarkdownExporter
import ir.mmd.androidDev.poemNotebook.data.utils.MarkdownParser
import ir.mmd.androidDev.poemNotebook.data.utils.MediaFiles
import ir.mmd.androidDev.poemNotebook.data.utils.Tags
import ir.mmd.androidDev.poemNotebook.ui.editor.NoteEditor
import ir.mmd.androidDev.poemNotebook.ui.theme.AppPalette
import ir.mmd.androidDev.poemNotebook.ui.theme.ReaderFont
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/** What the notebook screen shows for one folder. Swapped as a whole, so the parts always match. */
data class FolderContents(
    val folderId: Long? = null,
    val folders: List<FolderEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val previews: Map<Long, String> = emptyMap(),
    val isLoaded: Boolean = false
) {
    val isEmpty: Boolean get() = folders.isEmpty() && notes.isEmpty()
}

data class FolderCounts(val folders: Map<Long, Int> = emptyMap(), val notes: Map<Long, Int> = emptyMap())

/** A few lines from one of the user's own poems. */
data class Inspiration(val noteId: Long, val title: String, val lines: String)

/** A short message with an optional action, shown as a snackbar. */
class UiMessage(val text: String, val actionLabel: String? = null, val action: () -> Unit = {})

object SortMode {
    const val MANUAL = "manual"
    const val UPDATED = "updated"
    const val CREATED = "created"
    const val TITLE = "title"
    val ALL = listOf(MANUAL, UPDATED, CREATED, TITLE)
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class PoetryViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val repository = PoetryRepository(db)
    private val prefs = application.getSharedPreferences("poetry_prefs", Context.MODE_PRIVATE)

    // Outlives the ViewModel, so the last keystrokes are written even when the app is being closed
    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private fun tr(key: String) = Translations.get(key, isFarsi)

    // --- Global Configuration ---
    var isFarsi by mutableStateOf(true)
        private set
    var languageSetting by mutableStateOf(prefs.getString("language_setting", null) ?: "auto")
        private set
    var dateFormatSetting by mutableStateOf(prefs.getString("date_format_setting", null) ?: "gregorian") // "gregorian" or "persian"
        private set

    /** "system", "light" or "dark". Versions before 2.0 only stored the boolean "dark_theme". */
    var themeMode by mutableStateOf(
        prefs.getString("theme_mode", null) ?: when {
            !prefs.contains("dark_theme") -> "system"
            prefs.getBoolean("dark_theme", false) -> "dark"
            else -> "light"
        }
    )
        private set
    var palette by mutableStateOf(AppPalette.of(prefs.getString("palette", null)))
        private set
    var readerFont by mutableStateOf(ReaderFont.of(prefs.getString("reader_font", null)))
        private set
    var readerScale by mutableFloatStateOf(prefs.getFloat("reader_scale", 1f))
        private set
    var sortMode by mutableStateOf(prefs.getString("sort_mode", null)?.takeIf { it in SortMode.ALL } ?: SortMode.MANUAL)
        private set

    private fun updateIsFarsi() {
        isFarsi = when (languageSetting) {
            "fa" -> true
            "en" -> false
            else -> Locale.getDefault().language == "fa"
        }
    }

    fun setLanguage(setting: String) {
        languageSetting = setting
        prefs.edit { putString("language_setting", setting) }
        updateIsFarsi()
    }

    fun setDateFormat(setting: String) {
        dateFormatSetting = setting
        prefs.edit { putString("date_format_setting", setting) }
    }

    fun changeThemeMode(mode: String) {
        themeMode = mode
        prefs.edit {
            putString("theme_mode", mode)
            if (mode == "system") remove("dark_theme") else putBoolean("dark_theme", mode == "dark")
        }
    }

    fun changePalette(value: AppPalette) {
        palette = value
        prefs.edit { putString("palette", value.key) }
    }

    fun changeReaderFont(value: ReaderFont) {
        readerFont = value
        prefs.edit { putString("reader_font", value.key) }
    }

    fun changeReaderScale(value: Float) {
        readerScale = value.coerceIn(0.8f, 1.8f)
        prefs.edit { putFloat("reader_scale", readerScale) }
    }

    fun changeSortMode(mode: String) {
        sortMode = mode
        prefs.edit { putString("sort_mode", mode) }
    }

    fun formatNoteDate(timestamp: Long): String = DateUtils.formatNoteDate(timestamp, dateFormatSetting, isFarsi)

    // --- Messages ---
    var message by mutableStateOf<UiMessage?>(null)
        private set

    fun showMessage(text: String, actionLabel: String? = null, action: () -> Unit = {}) {
        message = UiMessage(text, actionLabel, action)
    }

    fun messageShown(shown: UiMessage) {
        if (message === shown) message = null
    }

    // --- Navigation: "explorer", "editor", "search", "settings", "trash" ---
    val screenStack = mutableStateListOf("explorer")
    val activeScreen: String get() = screenStack.last()

    fun navigateToScreen(screen: String) {
        if (screen == activeScreen) return
        // Going to a screen that is already open returns to it instead of stacking a second copy
        val existing = screenStack.indexOf(screen)
        if (existing >= 0) {
            while (screenStack.size > existing + 1) popScreen()
        } else {
            screenStack.add(screen)
        }
        searchVisible.value = screen == "search"
    }

    fun navigateBack() {
        if (screenStack.size > 1) popScreen() else navigateUp()
    }

    private fun popScreen() {
        if (screenStack.removeAt(screenStack.lastIndex) == "editor") closeEditor()
        searchVisible.value = activeScreen == "search"
    }

    // --- Exploration State ---
    var currentFolderId by mutableStateOf<Long?>(null)
        private set
    val folderStackByBreadcrumbs = mutableStateListOf<FolderEntity>()
    var contents by mutableStateOf(FolderContents())
        private set
    private var contentsJob: Job? = null

    fun navigateIntoFolder(folder: FolderEntity) {
        if (folderStackByBreadcrumbs.none { it.id == folder.id }) folderStackByBreadcrumbs.add(folder)
        openFolder(folder.id)
    }

    fun navigateUp() {
        folderStackByBreadcrumbs.removeLastOrNull()
        openFolder(folderStackByBreadcrumbs.lastOrNull()?.id)
    }

    fun navigateToBreadcrumbIndex(index: Int) {
        while (folderStackByBreadcrumbs.size > index + 1) folderStackByBreadcrumbs.removeAt(folderStackByBreadcrumbs.lastIndex)
        openFolder(folderStackByBreadcrumbs.lastOrNull()?.id)
    }

    private fun openFolder(id: Long?) {
        currentFolderId = id
        contentsJob?.cancel()
        contentsJob = viewModelScope.launch {
            combine(
                repository.getSubFoldersFlow(id),
                repository.getNotesInFolderFlow(id),
                repository.getPreviewBlocksFlow(id)
            ) { folders, notes, blocks ->
                val previews = blocks.groupBy { it.noteId }.mapValues { SearchEngine.preview(it.value, 200) }
                FolderContents(id, folders, notes, previews, isLoaded = true)
            }.flowOn(Dispatchers.Default).collect { contents = it }
        }
    }

    val allFoldersFlow: StateFlow<List<FolderEntity>> = repository.getAllFoldersFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Every tag in use, the most used first. */
    val allTagsFlow: StateFlow<List<String>> = repository.getAllNotesFlow()
        .map { notes ->
            notes.flatMap { Tags.parse(it.tags) }
                .groupBy { Tags.clean(it) }
                .entries.sortedWith(compareBy({ -it.value.size }, { it.key }))
                .map { it.key }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folderCounts: StateFlow<FolderCounts> =
        combine(repository.getSubFolderCountsFlow(), repository.getNoteCountsFlow()) { folders, notes ->
            FolderCounts(folders.associate { it.folderId to it.total }, notes.associate { it.folderId to it.total })
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FolderCounts())

    val trash: StateFlow<List<NoteEntity>> = repository.getTrashFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Folders and notes in the order they are shown. Pinned notes always come first. */
    fun arrange(contents: FolderContents): List<ExplorerItem> {
        val folders = contents.folders.map { ExplorerItem.Folder(it) }
        val (pinned, notes) = contents.notes.map { ExplorerItem.Note(it) }.partition { it.note.isPinned }
        val byTitle = compareBy<ExplorerItem, String>(String.CASE_INSENSITIVE_ORDER) {
            when (it) {
                is ExplorerItem.Folder -> it.folder.name
                is ExplorerItem.Note -> it.note.title
            }
        }
        return when (sortMode) {
            SortMode.UPDATED -> pinned.sortedByDescending { it.note.updatedAt } +
                folders.sortedWith(byTitle) + notes.sortedByDescending { it.note.updatedAt }
            SortMode.CREATED -> pinned.sortedByDescending { it.note.createdAt } +
                folders.sortedWith(byTitle) + notes.sortedByDescending { it.note.createdAt }
            SortMode.TITLE -> pinned.sortedWith(byTitle) + folders.sortedWith(byTitle) + notes.sortedWith(byTitle)
            else -> pinned.sortedBy { it.orderIndex } + (folders + notes).sortedBy { it.orderIndex }
        }
    }

    /** Stores the order the user dragged the items into. */
    fun saveOrder(items: List<ExplorerItem>) {
        val folderOrder = mutableMapOf<Long, Int>()
        val noteOrder = mutableMapOf<Long, Int>()
        items.forEachIndexed { index, item ->
            when (item) {
                is ExplorerItem.Folder -> folderOrder[item.id] = index
                is ExplorerItem.Note -> noteOrder[item.id] = index
            }
        }
        // Show the new order at once, the database catches up
        contents = contents.copy(
            folders = contents.folders.map { it.copy(orderIndex = folderOrder[it.id] ?: it.orderIndex) },
            notes = contents.notes.map { it.copy(orderIndex = noteOrder[it.id] ?: it.orderIndex) }
        )
        viewModelScope.launch { repository.updateOrderIndices(folderOrder, noteOrder) }
    }

    // --- Inspiration ---
    var inspiration by mutableStateOf<Inspiration?>(null)
        private set

    fun shuffleInspiration() {
        viewModelScope.launch {
            val current = inspiration?.noteId
            inspiration = withContext(Dispatchers.Default) {
                val notes = repository.getAllNotesFlow().first().associateBy { it.id }
                val pool = repository.getAllBlocksFlow().first()
                    .filter { it.noteId in notes && it.type in setOf(BlockType.PARAGRAPH, BlockType.VERSE, BlockType.BLOCKQUOTE) && it.content.isNotBlank() }
                    .groupBy { it.noteId }
                if (pool.size < 3) return@withContext null
                val (noteId, blocks) = pool.entries.filter { it.key != current }.random()
                val lines = blocks.random().content.lines().filter { it.isNotBlank() }
                // Start on an odd line so that the two hemistichs of a couplet stay together
                val start = (0 until maxOf(1, lines.size - 1) step 2).toList().random()
                Inspiration(noteId, notes.getValue(noteId).title, lines.drop(start).take(2).joinToString("\n") { it.trim() })
            }
        }
    }

    // --- Folder CRUD operations ---
    fun createFolder(name: String, parentId: Long? = currentFolderId) {
        viewModelScope.launch { repository.insertFolder(name.trim(), parentId) }
    }

    fun renameFolder(folderId: Long, newName: String) {
        viewModelScope.launch {
            repository.renameFolder(folderId, newName.trim())
            refreshBreadcrumbs()
        }
    }

    fun setFolderColor(folderId: Long, color: Int?) {
        viewModelScope.launch {
            repository.setFolderColor(folderId, color)
            refreshBreadcrumbs()
        }
    }

    fun moveFolder(folderId: Long, targetId: Long?) {
        viewModelScope.launch {
            showMessage(tr(if (repository.moveFolder(folderId, targetId)) "folder_moved" else "folder_move_into_itself"))
        }
    }

    fun deleteFolderCascade(folderId: Long) {
        viewModelScope.launch {
            val trashed = repository.deleteFolderAndTrashNotes(folderId)
            showMessage(
                if (trashed.isEmpty()) tr("folder_deleted") else tr("folder_deleted_notes_trashed"),
                if (trashed.isEmpty()) null else tr("trash")
            ) { navigateToScreen("trash") }
        }
    }

    fun deleteFolderMoveContentsUp(folderId: Long) {
        viewModelScope.launch { repository.deleteFolderAndMoveContentsUp(folderId) }
    }

    private suspend fun refreshBreadcrumbs() {
        folderStackByBreadcrumbs.toList().forEachIndexed { i, old ->
            val fresh = repository.getFolderById(old.id)
            if (fresh != null && folderStackByBreadcrumbs.getOrNull(i)?.id == old.id) folderStackByBreadcrumbs[i] = fresh
        }
    }

    // --- Note CRUD operations ---
    var activeNote by mutableStateOf<NoteEntity?>(null)
        private set
    var isEditing by mutableStateOf(false)
        private set
    var isRawMarkdownPreview by mutableStateOf(false)

    /** A note made with the "new" button and not written in yet. Leaving it untouched removes it again. */
    private var freshNoteId: Long? = null
    private var openJob: Job? = null

    val editor = NoteEditor(onChanged = ::scheduleSave)

    /** Opens an empty note straight away, ready for typing. */
    fun createNote(title: String = "") {
        openJob?.cancel()
        openJob = viewModelScope.launch {
            val noteId = repository.insertNote(title, currentFolderId)
            freshNoteId = noteId
            loadNote(noteId, edit = true)
        }
    }

    fun openNoteForEditing(noteId: Long, edit: Boolean = false) {
        openJob?.cancel()
        openJob = viewModelScope.launch { loadNote(noteId, edit) }
    }

    /** The screen is only shown once the note is there, so it never flashes the one opened before. */
    private suspend fun loadNote(noteId: Long, edit: Boolean) {
        flushSave()
        val note = repository.getNoteById(noteId) ?: return
        val blocks = repository.getBlocksForNote(noteId)
        editor.load(blocks)
        activeNote = note
        isEditing = edit
        isRawMarkdownPreview = false
        navigateToScreen("editor")
    }

    fun startEditing() {
        isRawMarkdownPreview = false
        isEditing = true
    }

    fun stopEditing() {
        isEditing = false
        editor.clearFocus()
        flushSave()
    }

    private fun closeEditor() {
        val note = activeNote
        val untouched = note != null && note.id == freshNoteId && note.title.isBlank() && note.tags.isBlank() && editor.isEmpty
        freshNoteId = null
        if (untouched) {
            saveJob?.cancel()
            pendingSave = null
            saveScope.launch { saveLock.withLock { repository.deleteNoteForever(note.id) } }
        } else {
            flushSave()
        }
        isEditing = false
        editor.clearFocus()
    }

    fun renameNoteActive(newName: String) {
        val note = activeNote ?: return
        activeNote = note.copy(title = newName)
        scheduleSave()
    }

    fun renameNote(noteId: Long, newTitle: String) {
        viewModelScope.launch { repository.updateNoteTitle(noteId, newTitle.trim()) }
    }

    fun updateNoteTags(tags: List<String>) {
        val note = activeNote ?: return
        val stored = Tags.join(tags)
        activeNote = note.copy(tags = stored)
        saveScope.launch { saveLock.withLock { repository.updateNoteTags(note.id, stored) } }
    }

    fun togglePinned(note: NoteEntity) {
        if (activeNote?.id == note.id) activeNote = activeNote?.copy(isPinned = !note.isPinned)
        viewModelScope.launch { repository.setPinned(note.id, !note.isPinned) }
    }

    fun toggleFavorite(note: NoteEntity) {
        if (activeNote?.id == note.id) activeNote = activeNote?.copy(isFavorite = !note.isFavorite)
        viewModelScope.launch { repository.setFavorite(note.id, !note.isFavorite) }
    }

    fun duplicateNote(note: NoteEntity, targetFolderId: Long? = note.folderId) {
        viewModelScope.launch {
            repository.duplicateNote(note.id, targetFolderId, tr("copy_suffix"))
            showMessage(tr("note_copied"))
        }
    }

    fun moveNote(noteId: Long, targetFolderId: Long?) {
        viewModelScope.launch {
            repository.moveNoteToFolder(noteId, targetFolderId)
            if (activeNote?.id == noteId) activeNote = activeNote?.copy(folderId = targetFolderId)
            showMessage(tr("move_note_success"))
        }
    }

    fun trashNote(noteId: Long) {
        if (activeNote?.id == noteId && activeScreen == "editor") navigateBack()
        viewModelScope.launch {
            repository.trashNote(noteId)
            showMessage(tr("note_trashed"), tr("undo")) { restoreNote(noteId) }
        }
    }

    fun restoreNote(noteId: Long) {
        viewModelScope.launch { repository.restoreNote(noteId) }
    }

    fun deleteNoteForever(noteId: Long) {
        viewModelScope.launch { repository.deleteNoteForever(noteId) }
    }

    fun emptyTrash() {
        viewModelScope.launch { repository.deleteTrashedBefore(Long.MAX_VALUE) }
    }

    // --- Saving ---
    private class PendingSave(val noteId: Long, val title: String, val blocks: List<BlockEntity>)

    private var pendingSave: PendingSave? = null
    private var saveJob: Job? = null
    private val saveLock = Mutex()

    private fun scheduleSave() {
        val note = activeNote ?: return
        pendingSave = PendingSave(note.id, note.title, editor.toEntities(note.id))
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(500)
            flushSave()
        }
    }

    /** Writes unsaved changes now. Called when leaving a note and when the app goes to the background. */
    fun flushSave() {
        val save = pendingSave ?: return
        pendingSave = null
        saveScope.launch {
            saveLock.withLock {
                if (repository.getNoteById(save.noteId)?.title != save.title) repository.updateNoteTitle(save.noteId, save.title)
                repository.saveBlocks(save.noteId, save.blocks)
            }
        }
    }

    // --- Import and export of single notes ---
    fun getAsMarkdownString(): String {
        val note = activeNote ?: return ""
        return MarkdownExporter.getAsMarkdownString(note.title, note.tags, editor.toEntities(note.id))
    }

    fun getAsPlainText(): String {
        val note = activeNote ?: return ""
        return MarkdownExporter.getAsPlainText(note.title, editor.toEntities(note.id))
    }

    fun importMarkdown(fileName: String, text: String) {
        openJob?.cancel()
        openJob = viewModelScope.launch {
            val doc = withContext(Dispatchers.Default) { MarkdownParser.parseDocument(text) }
            val title = doc.title.ifEmpty { fileName.substringBeforeLast('.').trim() }
            loadNote(repository.insertNote(title, currentFolderId, Tags.join(doc.tags), doc.blocks), edit = false)
        }
    }

    /** Text shared from another app becomes a new note in the root folder. */
    fun importSharedText(subject: String?, text: String) {
        openJob?.cancel()
        openJob = viewModelScope.launch {
            val block = BlockEntity(noteId = 0, type = BlockType.PARAGRAPH, content = text.trim(), orderIndex = 0)
            loadNote(repository.insertNote(subject.orEmpty().trim(), null, blocks = listOf(block)), edit = true)
        }
    }

    // --- Search ---
    private val searchVisible = MutableStateFlow(false) // the whole notebook is only read while searching
    private val searchState = MutableStateFlow(SearchRequest())
    var search by mutableStateOf(SearchRequest())
        private set
    var searchResults by mutableStateOf<List<SearchResultItem>>(emptyList())
        private set
    var recentSearches by mutableStateOf(prefs.getString("recent_searches", null)?.split('\n')?.filter { it.isNotBlank() } ?: emptyList())
        private set

    fun updateSearch(change: (SearchRequest) -> SearchRequest) {
        search = change(search)
        searchState.value = search
    }

    fun openSearch(tag: String = "", favoritesOnly: Boolean = false) {
        updateSearch { SearchRequest(tag = tag, favoritesOnly = favoritesOnly) }
        navigateToScreen("search")
    }

    fun rememberSearch() {
        val query = search.query.trim()
        if (query.length < 2) return
        recentSearches = (listOf(query) + recentSearches.filter { it != query }).take(8)
        prefs.edit { putString("recent_searches", recentSearches.joinToString("\n")) }
    }

    fun clearRecentSearches() {
        recentSearches = emptyList()
        prefs.edit { remove("recent_searches") }
    }

    private fun startSearch() {
        viewModelScope.launch {
            // One pipeline: a newer request or changed data always replaces the older result
            searchVisible.flatMapLatest { visible ->
                if (!visible) emptyFlow() else combine(
                    searchState.debounce { if (it.query.isEmpty()) 0L else 120L }.distinctUntilChanged(),
                    repository.getAllNotesFlow(),
                    repository.getAllBlocksFlow().map { blocks -> blocks.groupBy { it.noteId } },
                    repository.getAllFoldersFlow()
                ) { request, notes, blocks, folders -> SearchEngine.search(request, notes, blocks, folders) }
            }.flowOn(Dispatchers.Default).collect { searchResults = it }
        }
    }

    // --- Secret Prune All Data ---
    private var settingsTapCount = 0
    private var lastSettingsTapTime = 0L
    var showPruneDialog by mutableStateOf(false)
        private set
    var pruneConfirmText by mutableStateOf("")

    fun onSettingsTitleTap() {
        val now = System.currentTimeMillis()
        if (now - lastSettingsTapTime > 2000) settingsTapCount = 0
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

    fun pruneAllData() {
        viewModelScope.launch {
            repository.deleteEverything()
            withContext(Dispatchers.IO) {
                BackupHelper.safetyCopy(getApplication()).delete()
                MediaFiles.dir(getApplication()).deleteRecursively()
            }
            hasSafetyCopy = false
            clearRecentSearches()
            resetAfterDataChange()
            dismissPruneDialog()
            navigateToScreen("explorer")
            showMessage(tr("prune_success"))
        }
    }

    private fun resetAfterDataChange() {
        pendingSave = null
        activeNote = null
        editor.load(emptyList())
        inspiration = null
        folderStackByBreadcrumbs.clear()
        openFolder(null)
        shuffleInspiration()
    }

    // --- ZIP Archiving Exports / Imports ---
    var isBusy by mutableStateOf(false)
        private set
    var hasSafetyCopy by mutableStateOf(BackupHelper.safetyCopy(application).isFile)
        private set

    fun exportBackup(onReady: (File) -> Unit) {
        runBusy {
            val zipFile = BackupHelper.exportToZip(getApplication(), db)
            if (zipFile != null) onReady(zipFile) else showMessage(tr("backup_failed"))
        }
    }

    fun importBackup(zipFile: File, mode: ImportMode) = import(zipFile, "restore") { file ->
        BackupHelper.importFromZip(getApplication(), file, db, mode)
    }

    fun importOldVersion(zipFile: File, mode: ImportMode) = import(zipFile, "restore") { file ->
        BackupHelper.importFromOldVersion(getApplication(), file, db, mode)
    }

    /** Brings back the notebook as it was before the last restore replaced it. */
    fun undoLastRestore() {
        val copy = File(getApplication<Application>().cacheDir, "undo_restore.zip")
        import(copy, "restore") { file ->
            BackupHelper.safetyCopy(getApplication()).copyTo(file, overwrite = true)
            BackupHelper.importFromZip(getApplication(), file, db, ImportMode.REPLACE)
        }
    }

    private fun import(file: File, messageKey: String, run: suspend (File) -> Boolean) {
        runBusy {
            val success = withContext(Dispatchers.IO) { run(file).also { file.delete() } }
            if (success) resetAfterDataChange()
            hasSafetyCopy = BackupHelper.safetyCopy(getApplication()).isFile
            showMessage(tr(if (success) "${messageKey}_success" else "${messageKey}_failed"))
        }
    }

    private fun runBusy(work: suspend () -> Unit) {
        if (isBusy) return
        isBusy = true
        viewModelScope.launch {
            try {
                work()
            } finally {
                isBusy = false
            }
        }
    }

    init {
        updateIsFarsi()
        openFolder(null)
        startSearch()
        shuffleInspiration()
        viewModelScope.launch { repository.deleteTrashedBefore(System.currentTimeMillis() - TRASH_DAYS * 86_400_000L) }
    }

    companion object {
        const val TRASH_DAYS = 30L
    }
}
