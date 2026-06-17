package ir.mmd.androidDev.poemNotebook.data.model

import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity

data class SearchResultItem(
	val note: NoteEntity,
	val snippet: String,
	val parentFolderName: String
)
