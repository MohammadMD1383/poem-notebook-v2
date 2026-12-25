package ir.mmd.androidDev.poemNotebook

import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import ir.mmd.androidDev.poemNotebook.data.database.FolderEntity
import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity
import ir.mmd.androidDev.poemNotebook.data.search.SearchEngine
import ir.mmd.androidDev.poemNotebook.data.search.SearchRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private val folders = listOf(FolderEntity(id = 1, name = "classic"), FolderEntity(id = 2, name = "ghazal", parentId = 1))
    private val notes = listOf(
        NoteEntity(id = 1, title = "الا یا ایها الساقی", folderId = 2, tags = "حافظ,غزل قدیمی"),
        NoteEntity(id = 2, title = "Snow", tags = "Winter", isFavorite = true),
        NoteEntity(id = 3, title = "deleted", tags = "حافظ", deletedAt = 5)
    )
    private val blocks = mapOf(
        1L to listOf(BlockEntity(noteId = 1, type = "PARAGRAPH", content = "که عشق آسان نمود اول\nمی‌رود کشتی", orderIndex = 0)),
        2L to listOf(
            BlockEntity(noteId = 2, type = "PARAGRAPH", content = "Falling softly", orderIndex = 0),
            BlockEntity(noteId = 2, type = "IMAGE", content = "/files/media/secret.jpg", orderIndex = 1, meta = "white hill")
        )
    )

    private fun find(request: SearchRequest) = SearchEngine.search(request, notes.filter { it.deletedAt == null }, blocks, folders).map { it.note.id }.distinct()
    private fun find(query: String) = find(SearchRequest(query = query))

    @Test
    fun `tags are found with and without the hash`() {
        assertEquals(listOf(1L), find("حافظ"))
        assertEquals(listOf(1L), find("#حافظ"))
        assertEquals(listOf(2L), find("#winter"))
        assertEquals(listOf(1L), find("#غزل قدیمی"))
        assertTrue(find("#عشق").isEmpty())
        assertEquals(listOf(1L), find(SearchRequest(tag = "حافظ")))
        assertEquals(listOf(2L), find(SearchRequest(tag = "winter")))
    }

    @Test
    fun `Arabic keyboards and half spaces make no difference`() {
        assertEquals(listOf(1L), find("الساقي")) // Arabic yeh
        assertEquals(listOf(1L), find("كشتى")) // Arabic kaf and alef maksura
        assertEquals(listOf(1L), find("می رود"))
        assertEquals(listOf(1L), find(SearchRequest(tag = "غزل قديمي")))
    }

    @Test
    fun `captions are searched but file paths are not`() {
        assertEquals(listOf(2L), find("white hill"))
        assertTrue(find("secret").isEmpty())
    }

    @Test
    fun `folder filter includes the folders inside`() {
        assertEquals(listOf(1L), find(SearchRequest(query = "عشق", folderId = 1)))
        assertTrue(find(SearchRequest(query = "snow", folderId = 1)).isEmpty())
    }

    @Test
    fun `favorites and patterns`() {
        assertEquals(listOf(2L), find(SearchRequest(favoritesOnly = true)))
        assertEquals(listOf(2L), find(SearchRequest(query = "f\\w+ing", isRegex = true)))
        assertTrue(find(SearchRequest(query = "(", isRegex = true)).isEmpty())
    }

    @Test
    fun `matches point at the right characters`() {
        val item = SearchEngine.search(SearchRequest(query = "كشتي"), notes.take(1), blocks, folders).single()
        val range = item.snippetMatches.first()
        assertEquals("کشتی", item.snippet.substring(range.first, range.last + 1))
    }
}
