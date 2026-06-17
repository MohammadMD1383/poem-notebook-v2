package ir.mmd.androidDev.poemNotebook.data.model

import ir.mmd.androidDev.poemNotebook.data.database.FolderEntity
import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity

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
