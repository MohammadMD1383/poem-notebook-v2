package ir.mmd.androidDev.poemNotebook.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY orderIndex ASC, name ASC")
    fun getAllFoldersFlow(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE parentId IS :parentId ORDER BY orderIndex ASC, name ASC")
    fun getSubFoldersFlow(parentId: Long?): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE parentId IS :parentId ORDER BY orderIndex ASC, name ASC")
    suspend fun getSubFolders(parentId: Long?): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun getFolderById(id: Long): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: FolderEntity): Long

    @Update
    suspend fun updateFolder(folder: FolderEntity)

    @Delete
    suspend fun deleteFolder(folder: FolderEntity)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE folderId IS :folderId ORDER BY orderIndex ASC, updatedAt DESC")
    fun getNotesInFolderFlow(folderId: Long?): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE folderId IS :folderId ORDER BY orderIndex ASC, updatedAt DESC")
    suspend fun getNotesInFolder(folderId: Long?): List<NoteEntity>

    @Query("SELECT * FROM notes ORDER BY orderIndex ASC, updatedAt DESC")
    fun getAllNotesFlow(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getNoteById(id: Long): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Delete
    suspend fun deleteNote(note: NoteEntity)
}

@Dao
interface BlockDao {
    @Query("SELECT * FROM blocks WHERE noteId = :noteId ORDER BY orderIndex ASC")
    fun getBlocksForNoteFlow(noteId: Long): Flow<List<BlockEntity>>

    @Query("SELECT * FROM blocks WHERE noteId = :noteId ORDER BY orderIndex ASC")
    suspend fun getBlocksForNote(noteId: Long): List<BlockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlock(block: BlockEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlocks(blocks: List<BlockEntity>)

    @Update
    suspend fun updateBlock(block: BlockEntity)

    @Delete
    suspend fun deleteBlock(block: BlockEntity)

    @Query("DELETE FROM blocks WHERE noteId = :noteId")
    suspend fun deleteBlocksForNote(noteId: Long)
}
