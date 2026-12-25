package ir.mmd.androidDev.poemNotebook.data.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "folders", indices = [Index("parentId")])
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val parentId: Long? = null,
    val orderIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val color: Int? = null // index into the folder accent palette, null = theme default
)

@Entity(tableName = "notes", indices = [Index("folderId")])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val folderId: Long? = null, // null means root folder
    val orderIndex: Int = 0,
    val tags: String = "", // Comma-separated list, e.g. "شعر,حافظ"
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val isPinned: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isFavorite: Boolean = false,
    val deletedAt: Long? = null // null = live, otherwise the time it was moved to the trash
)

@Entity(tableName = "blocks", indices = [Index("noteId")])
data class BlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long,
    val type: String, // see BlockType
    val content: String, // Always plain text (or serialized JSON for table, file path for image)
    val orderIndex: Int,
    val isRtl: Boolean? = null, // null = auto, true = manual RTL, false = manual LTR
    val meta: String? = null, // Code language, image caption, first list number, checklist state, callout tone
    val alignment: String? = null, // For LEFT, CENTER, RIGHT alignment override
    val spans: String? = null // Inline formatting as JSON, see SpanCodec. Kept apart so content stays plain
)
