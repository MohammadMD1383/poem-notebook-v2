package ir.mmd.androidDev.poemNotebook.data.repository

import ir.mmd.androidDev.poemNotebook.data.database.AppDatabase
import ir.mmd.androidDev.poemNotebook.data.database.FolderEntity
import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity
import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PoetryRepository(db: AppDatabase) {
    private val folderDao = db.folderDao()
    private val noteDao = db.noteDao()
    private val blockDao = db.blockDao()

    // --- Folder Operations ---

    fun getAllFoldersFlow(): Flow<List<FolderEntity>> {
        return folderDao.getAllFoldersFlow()
    }

    fun getSubFoldersFlow(parentId: Long?): Flow<List<FolderEntity>> {
        return folderDao.getSubFoldersFlow(parentId)
    }

    suspend fun getFolderById(id: Long): FolderEntity? = withContext(Dispatchers.IO) {
        folderDao.getFolderById(id)
    }

    suspend fun insertFolder(name: String, parentId: Long?): Long = withContext(Dispatchers.IO) {
        val folder = FolderEntity(name = name, parentId = parentId)
        folderDao.insertFolder(folder)
    }

    suspend fun renameFolder(id: Long, newName: String) = withContext(Dispatchers.IO) {
        val folder = folderDao.getFolderById(id)
        if (folder != null) {
            folderDao.updateFolder(folder.copy(name = newName, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun deleteFolderAndCascade(folderId: Long): Unit = withContext(Dispatchers.IO) {
        // Recursively delete subfolders
        val subFolders = folderDao.getSubFolders(folderId)
        for (sub in subFolders) {
            deleteFolderAndCascade(sub.id)
        }
        // Delete all notes in this folder
        val notes = noteDao.getNotesInFolder(folderId)
        for (note in notes) {
            deleteNoteAndCascade(note.id)
        }
        // Delete the folder itself
        val folder = folderDao.getFolderById(folderId)
        if (folder != null) {
            folderDao.deleteFolder(folder)
        }
    }

    suspend fun deleteFolderAndMoveContentsUp(folderId: Long): Unit = withContext(Dispatchers.IO) {
        val folder = folderDao.getFolderById(folderId) ?: return@withContext
        val parentId = folder.parentId

        // Move subfolders up to parent folder level
        val subFolders = folderDao.getSubFolders(folderId)
        for (sub in subFolders) {
            folderDao.updateFolder(sub.copy(parentId = parentId, updatedAt = System.currentTimeMillis()))
        }

        // Move notes inside to parent folder level
        val notes = noteDao.getNotesInFolder(folderId)
        for (note in notes) {
            noteDao.updateNote(note.copy(folderId = parentId, updatedAt = System.currentTimeMillis()))
        }

        // Delete original folder
        folderDao.deleteFolder(folder)
    }

    // --- Note Operations ---

    fun getNotesInFolderFlow(folderId: Long?): Flow<List<NoteEntity>> {
        return noteDao.getNotesInFolderFlow(folderId)
    }

    fun getAllNotesFlow(): Flow<List<NoteEntity>> {
        return noteDao.getAllNotesFlow()
    }

    suspend fun getNoteById(id: Long): NoteEntity? = withContext(Dispatchers.IO) {
        noteDao.getNoteById(id)
    }

    suspend fun insertNote(title: String, folderId: Long?, tags: String = ""): Long = withContext(Dispatchers.IO) {
        val note = NoteEntity(title = title, folderId = folderId, tags = tags)
        val noteId = noteDao.insertNote(note)
        // Insert a default empty paragraph block so note has initial content
        val initialBlock = BlockEntity(
            noteId = noteId,
            type = "PARAGRAPH",
            content = "",
            orderIndex = 0
        )
        blockDao.insertBlock(initialBlock)
        noteId
    }

    suspend fun updateNoteTitle(id: Long, newTitle: String) = withContext(Dispatchers.IO) {
        val note = noteDao.getNoteById(id)
        if (note != null) {
            noteDao.updateNote(note.copy(title = newTitle, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun updateNoteTags(id: Long, newTags: String) = withContext(Dispatchers.IO) {
        val note = noteDao.getNoteById(id)
        if (note != null) {
            noteDao.updateNote(note.copy(tags = newTags, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun deleteNoteAndCascade(noteId: Long) = withContext(Dispatchers.IO) {
        val note = noteDao.getNoteById(noteId)
        if (note != null) {
            blockDao.deleteBlocksForNote(noteId)
            noteDao.deleteNote(note)
        }
    }

    suspend fun moveNoteToFolder(noteId: Long, targetFolderId: Long?) = withContext(Dispatchers.IO) {
        val note = noteDao.getNoteById(noteId)
        if (note != null) {
            noteDao.updateNote(note.copy(folderId = targetFolderId, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun duplicateNote(noteId: Long) = withContext(Dispatchers.IO) {
        val originalNote = noteDao.getNoteById(noteId) ?: return@withContext
        val originalBlocks = blockDao.getBlocksForNote(noteId)

        val duplicatedNoteId = noteDao.insertNote(
            NoteEntity(
                title = "${originalNote.title} (کپی)",
                folderId = originalNote.folderId,
                tags = originalNote.tags
            )
        )

        // Clear default initial block before inserting copy
        blockDao.deleteBlocksForNote(duplicatedNoteId)

        val duplicatedBlocks = originalBlocks.map { block ->
            block.copy(id = 0, noteId = duplicatedNoteId)
        }
        blockDao.insertBlocks(duplicatedBlocks)
    }

    suspend fun duplicateNoteToFolder(noteId: Long, targetFolderId: Long?) = withContext(Dispatchers.IO) {
        val originalNote = noteDao.getNoteById(noteId) ?: return@withContext
        val originalBlocks = blockDao.getBlocksForNote(noteId)

        val suffix = if (originalNote.title.endsWith(" (کپی)") || originalNote.title.contains("(Copy)")) "" else " (کپی)"
        val duplicatedNoteId = noteDao.insertNote(
            NoteEntity(
                title = "${originalNote.title}$suffix",
                folderId = targetFolderId,
                tags = originalNote.tags
            )
        )

        // Clear default initial block before inserting copy
        blockDao.deleteBlocksForNote(duplicatedNoteId)

        val duplicatedBlocks = originalBlocks.map { block ->
            block.copy(id = 0, noteId = duplicatedNoteId)
        }
        blockDao.insertBlocks(duplicatedBlocks)
    }

    // --- Block Operations ---

    @Suppress("unused")
    fun getBlocksForNoteFlow(noteId: Long): Flow<List<BlockEntity>> {
        return blockDao.getBlocksForNoteFlow(noteId)
    }

    suspend fun getBlocksForNote(noteId: Long): List<BlockEntity> = withContext(Dispatchers.IO) {
        blockDao.getBlocksForNote(noteId)
    }

    suspend fun saveBlocks(noteId: Long, blocks: List<BlockEntity>) = withContext(Dispatchers.IO) {
        // Rewrite all blocks with clean, sequential indexes
        blockDao.deleteBlocksForNote(noteId)
        val preparedBlocks = blocks.mapIndexed { index, block ->
            block.copy(id = 0, noteId = noteId, orderIndex = index)
        }
        blockDao.insertBlocks(preparedBlocks)

        // Update note modification date
        val note = noteDao.getNoteById(noteId)
        if (note != null) {
            noteDao.updateNote(note.copy(updatedAt = System.currentTimeMillis()))
        }
    }
}
