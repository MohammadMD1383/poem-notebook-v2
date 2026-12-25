package ir.mmd.androidDev.poemNotebook.data.repository

import androidx.room.withTransaction
import ir.mmd.androidDev.poemNotebook.data.database.AppDatabase
import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import ir.mmd.androidDev.poemNotebook.data.database.FolderEntity
import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity
import ir.mmd.androidDev.poemNotebook.data.model.BlockType
import ir.mmd.androidDev.poemNotebook.data.search.SearchEngine
import kotlinx.coroutines.flow.Flow

class PoetryRepository(private val db: AppDatabase) {
    private val folderDao = db.folderDao()
    private val noteDao = db.noteDao()
    private val blockDao = db.blockDao()

    private fun now() = System.currentTimeMillis()

    // --- Folder Operations ---

    fun getAllFoldersFlow(): Flow<List<FolderEntity>> = folderDao.getAllFoldersFlow()
    fun getSubFoldersFlow(parentId: Long?): Flow<List<FolderEntity>> = folderDao.getSubFoldersFlow(parentId)
    fun getSubFolderCountsFlow() = folderDao.getSubFolderCountsFlow()
    fun getNoteCountsFlow() = noteDao.getNoteCountsFlow()

    suspend fun getFolderById(id: Long): FolderEntity? = folderDao.getFolderById(id)

    suspend fun insertFolder(name: String, parentId: Long?): Long = db.withTransaction {
        folderDao.insertFolder(
            FolderEntity(name = name, parentId = parentId, orderIndex = folderDao.getMaxOrderIndex(parentId) + 1)
        )
    }

    suspend fun renameFolder(id: Long, newName: String) = folderDao.rename(id, newName, now())

    suspend fun setFolderColor(id: Long, color: Int?) = folderDao.setColor(id, color)

    /** Returns false when the target is the folder itself or lies inside it. */
    suspend fun moveFolder(id: Long, targetId: Long?): Boolean = db.withTransaction {
        val inside = SearchEngine.withDescendants(id, folderDao.getAllFolders())
        if (targetId in inside) return@withTransaction false
        folderDao.setParent(id, targetId, folderDao.getMaxOrderIndex(targetId) + 1)
        true
    }

    /** Deletes the folder tree. The notes inside go to the trash, not away. */
    suspend fun deleteFolderAndTrashNotes(folderId: Long): List<Long> = db.withTransaction {
        val trashed = mutableListOf<Long>()
        val time = now()
        SearchEngine.withDescendants(folderId, folderDao.getAllFolders()).forEach { id ->
            noteDao.getNotesInFolder(id).forEach {
                noteDao.setDeletedAt(it.id, time)
                trashed += it.id
            }
            folderDao.deleteById(id)
        }
        trashed
    }

    suspend fun deleteFolderAndMoveContentsUp(folderId: Long) = db.withTransaction {
        val folder = folderDao.getFolderById(folderId) ?: return@withTransaction
        var order = folderDao.getMaxOrderIndex(folder.parentId)
        folderDao.getSubFolders(folderId).forEach { folderDao.setParent(it.id, folder.parentId, ++order) }
        noteDao.getNotesInFolder(folderId).forEach { noteDao.setFolder(it.id, folder.parentId, ++order) }
        folderDao.deleteById(folderId)
    }

    // --- Note Operations ---

    fun getNotesInFolderFlow(folderId: Long?): Flow<List<NoteEntity>> = noteDao.getNotesInFolderFlow(folderId)
    fun getAllNotesFlow(): Flow<List<NoteEntity>> = noteDao.getAllNotesFlow()
    fun getTrashFlow(): Flow<List<NoteEntity>> = noteDao.getTrashFlow()

    suspend fun getNoteById(id: Long): NoteEntity? = noteDao.getNoteById(id)

    suspend fun insertNote(
        title: String,
        folderId: Long?,
        tags: String = "",
        blocks: List<BlockEntity> = listOf(BlockEntity(noteId = 0, type = BlockType.PARAGRAPH, content = "", orderIndex = 0))
    ): Long = db.withTransaction {
        val noteId = noteDao.insertNote(
            NoteEntity(title = title, folderId = folderId, orderIndex = folderDao.getMaxOrderIndex(folderId) + 1, tags = tags)
        )
        blockDao.insertBlocks(blocks.mapIndexed { i, b -> b.copy(id = 0, noteId = noteId, orderIndex = i) })
        noteId
    }

    suspend fun updateNoteTitle(id: Long, newTitle: String) = noteDao.setTitle(id, newTitle, now())
    suspend fun updateNoteTags(id: Long, newTags: String) = noteDao.setTags(id, newTags, now())
    suspend fun setPinned(id: Long, pinned: Boolean) = noteDao.setPinned(id, pinned)
    suspend fun setFavorite(id: Long, favorite: Boolean) = noteDao.setFavorite(id, favorite)

    suspend fun moveNoteToFolder(noteId: Long, targetFolderId: Long?) = db.withTransaction {
        noteDao.setFolder(noteId, targetFolderId, folderDao.getMaxOrderIndex(targetFolderId) + 1)
    }

    suspend fun duplicateNote(noteId: Long, targetFolderId: Long?, copySuffix: String): Long? = db.withTransaction {
        val original = noteDao.getNoteById(noteId) ?: return@withTransaction null
        insertNote(
            title = original.title.removeSuffix(copySuffix) + copySuffix,
            folderId = targetFolderId,
            tags = original.tags,
            blocks = blockDao.getBlocksForNote(noteId)
        )
    }

    // --- Trash ---

    suspend fun trashNote(noteId: Long) = noteDao.setDeletedAt(noteId, now())

    /** A note whose folder is gone comes back in the root folder. */
    suspend fun restoreNote(noteId: Long) = db.withTransaction {
        val note = noteDao.getNoteById(noteId) ?: return@withTransaction
        if (note.folderId != null && folderDao.getFolderById(note.folderId) == null) moveNoteToFolder(noteId, null)
        noteDao.setDeletedAt(noteId, null)
    }

    suspend fun deleteNoteForever(noteId: Long) = db.withTransaction {
        blockDao.deleteBlocksForNote(noteId)
        noteDao.deleteById(noteId)
    }

    suspend fun deleteTrashedBefore(time: Long) = db.withTransaction {
        noteDao.getTrashedBefore(time).forEach { deleteNoteForever(it) }
    }

    suspend fun updateOrderIndices(folderIds: Map<Long, Int>, noteIds: Map<Long, Int>) = db.withTransaction {
        folderIds.forEach { (id, order) -> folderDao.setOrderIndex(id, order) }
        noteIds.forEach { (id, order) -> noteDao.setOrderIndex(id, order) }
    }

    suspend fun deleteEverything() = db.withTransaction {
        blockDao.deleteAll()
        noteDao.deleteAll()
        folderDao.deleteAll()
    }

    // --- Block Operations ---

    fun getAllBlocksFlow(): Flow<List<BlockEntity>> = blockDao.getAllBlocksFlow()
    fun getPreviewBlocksFlow(folderId: Long?): Flow<List<BlockEntity>> = blockDao.getPreviewBlocksFlow(folderId)

    suspend fun getBlocksForNote(noteId: Long): List<BlockEntity> = blockDao.getBlocksForNote(noteId)

    /** One transaction, so a crash or a second save can never leave a note half written. */
    suspend fun saveBlocks(noteId: Long, blocks: List<BlockEntity>) = db.withTransaction {
        if (noteDao.getNoteById(noteId) == null) return@withTransaction
        blockDao.deleteBlocksForNote(noteId)
        blockDao.insertBlocks(blocks.mapIndexed { i, b -> b.copy(id = 0, noteId = noteId, orderIndex = i) })
        noteDao.touch(noteId, now())
    }
}
