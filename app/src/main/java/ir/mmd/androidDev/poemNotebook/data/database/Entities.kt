package ir.mmd.androidDev.poemNotebook.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val parentId: Long? = null,
    val orderIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val folderId: Long? = null, // null means root folder
    val orderIndex: Int = 0,
    val tags: String = "", // Comma-separated list, e.g. "شعر,حافظ"
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "blocks")
data class BlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long,
    val type: String, // PARAGRAPH, H1, H2, H3, BULLET_LIST, NUMBER_LIST, BLOCKQUOTE, CODE, TABLE, IMAGE, DIVIDER
    val content: String, // String content (or serialized JSON for table)
    val orderIndex: Int,
    val isRtl: Boolean? = null, // null = auto, true = manual RTL, false = manual LTR
    val meta: String? = null, // For code language, image caption, table rows/cols
    val alignment: String? = null // For LEFT, CENTER, RIGHT alignment override
)
