package ir.mmd.androidDev.poemNotebook.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

data class FolderCount(val folderId: Long, val total: Int)

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY orderIndex ASC, name ASC")
    fun getAllFoldersFlow(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders ORDER BY orderIndex ASC, name ASC")
    suspend fun getAllFolders(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE parentId IS :parentId ORDER BY orderIndex ASC, name ASC")
    fun getSubFoldersFlow(parentId: Long?): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE parentId IS :parentId ORDER BY orderIndex ASC, name ASC")
    suspend fun getSubFolders(parentId: Long?): List<FolderEntity>

    @Query("SELECT parentId AS folderId, COUNT(*) AS total FROM folders WHERE parentId IS NOT NULL GROUP BY parentId")
    fun getSubFolderCountsFlow(): Flow<List<FolderCount>>

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun getFolderById(id: Long): FolderEntity?

    @Query("SELECT COALESCE(MAX(orderIndex), 0) FROM (SELECT orderIndex FROM folders WHERE parentId IS :parentId UNION ALL SELECT orderIndex FROM notes WHERE folderId IS :parentId AND deletedAt IS NULL)")
    suspend fun getMaxOrderIndex(parentId: Long?): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: FolderEntity): Long

    @Query("UPDATE folders SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: Long, name: String, now: Long)

    @Query("UPDATE folders SET color = :color WHERE id = :id")
    suspend fun setColor(id: Long, color: Int?)

    @Query("UPDATE folders SET parentId = :parentId, orderIndex = :orderIndex WHERE id = :id")
    suspend fun setParent(id: Long, parentId: Long?, orderIndex: Int)

    @Query("UPDATE folders SET orderIndex = :orderIndex WHERE id = :id")
    suspend fun setOrderIndex(id: Long, orderIndex: Int)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM folders")
    suspend fun deleteAll()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE folderId IS :folderId AND deletedAt IS NULL ORDER BY orderIndex ASC, updatedAt DESC")
    fun getNotesInFolderFlow(folderId: Long?): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE folderId IS :folderId AND deletedAt IS NULL ORDER BY orderIndex ASC, updatedAt DESC")
    suspend fun getNotesInFolder(folderId: Long?): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    fun getAllNotesFlow(): Flow<List<NoteEntity>>

    /** Every row, trash included. For backups. */
    @Query("SELECT * FROM notes")
    suspend fun getAllNotesWithTrash(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun getTrashFlow(): Flow<List<NoteEntity>>

    @Query("SELECT folderId, COUNT(*) AS total FROM notes WHERE folderId IS NOT NULL AND deletedAt IS NULL GROUP BY folderId")
    fun getNoteCountsFlow(): Flow<List<FolderCount>>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getNoteById(id: Long): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    // Single-column updates on purpose: writing back a whole NoteEntity that was read earlier can
    // silently undo a change (tags, title) made in between.
    @Query("UPDATE notes SET title = :title, updatedAt = :now WHERE id = :id")
    suspend fun setTitle(id: Long, title: String, now: Long)

    @Query("UPDATE notes SET tags = :tags, updatedAt = :now WHERE id = :id")
    suspend fun setTags(id: Long, tags: String, now: Long)

    @Query("UPDATE notes SET updatedAt = :now WHERE id = :id")
    suspend fun touch(id: Long, now: Long)

    @Query("UPDATE notes SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("UPDATE notes SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE notes SET folderId = :folderId, orderIndex = :orderIndex WHERE id = :id")
    suspend fun setFolder(id: Long, folderId: Long?, orderIndex: Int)

    @Query("UPDATE notes SET orderIndex = :orderIndex WHERE id = :id")
    suspend fun setOrderIndex(id: Long, orderIndex: Int)

    @Query("UPDATE notes SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun setDeletedAt(id: Long, deletedAt: Long?)

    @Query("SELECT id FROM notes WHERE deletedAt IS NOT NULL AND deletedAt <= :before")
    suspend fun getTrashedBefore(before: Long): List<Long>

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM notes")
    suspend fun deleteAll()
}

@Dao
interface BlockDao {
    @Query("SELECT * FROM blocks WHERE noteId = :noteId ORDER BY orderIndex ASC")
    suspend fun getBlocksForNote(noteId: Long): List<BlockEntity>

    @Query("SELECT * FROM blocks ORDER BY noteId ASC, orderIndex ASC")
    fun getAllBlocksFlow(): Flow<List<BlockEntity>>

    @Query("SELECT * FROM blocks ORDER BY noteId ASC, orderIndex ASC")
    suspend fun getAllBlocks(): List<BlockEntity>

    /** The first few blocks of each note in a folder, for card previews. */
    @Query("SELECT * FROM blocks WHERE orderIndex < 6 AND noteId IN (SELECT id FROM notes WHERE folderId IS :folderId AND deletedAt IS NULL) ORDER BY noteId ASC, orderIndex ASC")
    fun getPreviewBlocksFlow(folderId: Long?): Flow<List<BlockEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlocks(blocks: List<BlockEntity>)

    @Query("DELETE FROM blocks WHERE noteId = :noteId")
    suspend fun deleteBlocksForNote(noteId: Long)

    @Query("DELETE FROM blocks")
    suspend fun deleteAll()
}
