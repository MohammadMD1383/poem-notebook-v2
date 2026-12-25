package ir.mmd.androidDev.poemNotebook

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.mmd.androidDev.poemNotebook.data.database.AppDatabase
import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import ir.mmd.androidDev.poemNotebook.data.database.FolderEntity
import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity
import ir.mmd.androidDev.poemNotebook.data.repository.BackupHelper
import ir.mmd.androidDev.poemNotebook.data.repository.ImportMode
import ir.mmd.androidDev.poemNotebook.data.utils.MediaFiles
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class BackupTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()

    @After
    fun close() = db.close()

    private fun zip(vararg entries: Pair<String, String>) = File(context.cacheDir, "test.zip").apply {
        ZipOutputStream(outputStream()).use { zip ->
            entries.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
    }

    /** As written by version 1.1.0, which knew no pins, trash, colors or inline formatting. */
    private val oldBackup = """
        {
          "folders": [
            {"id": 3, "name": "child", "parentId": 2, "orderIndex": 0, "createdAt": 1, "updatedAt": 1},
            {"id": 2, "name": "parent", "parentId": null, "orderIndex": 1, "createdAt": 1, "updatedAt": 1}
          ],
          "notes": [{"id": 9, "title": "poem", "folderId": 3, "orderIndex": 0, "tags": "a,b", "createdAt": 5, "updatedAt": 6}],
          "blocks": [
            {"id": 1, "noteId": 9, "type": "PARAGRAPH", "content": "text", "orderIndex": 0, "isRtl": false, "meta": null, "alignment": "LEFT"},
            {"id": 2, "noteId": 9, "type": "IMAGE", "content": "/data/user/0/old.phone/files/media/x.jpg", "orderIndex": 1, "isRtl": null, "meta": "caption", "alignment": null}
          ]
        }
    """.trimIndent()

    @Test
    fun `backup of an older version is restored completely`() = runBlocking {
        assertTrue(BackupHelper.importFromZip(context, zip("backup_data.json" to oldBackup, "media/x.jpg" to "picture"), db))
        val folders = db.folderDao().getAllFolders().associateBy { it.name }
        assertEquals(folders.getValue("parent").id, folders.getValue("child").parentId)
        val note = db.noteDao().getAllNotesWithTrash().single()
        assertEquals(folders.getValue("child").id, note.folderId)
        assertEquals("a,b", note.tags)
        assertEquals(6L, note.updatedAt)
        val blocks = db.blockDao().getBlocksForNote(note.id)
        assertEquals("text", blocks[0].content)
        assertEquals(false, blocks[0].isRtl)
        assertEquals("caption", blocks[1].meta)
        // The path of the old phone now points to the picture that came with the backup
        assertEquals("picture", MediaFiles.resolve(context, blocks[1].content)!!.readText())
    }

    private suspend fun fillNotebook() {
        val folder = db.folderDao().insertFolder(FolderEntity(name = "f", color = 2))
        db.noteDao().insertNote(NoteEntity(id = 9, title = "mine", folderId = folder, tags = "t", isPinned = true, isFavorite = true))
        db.noteDao().insertNote(NoteEntity(id = 10, title = "trashed", deletedAt = 77))
        db.blockDao().insertBlocks(listOf(BlockEntity(noteId = 9, type = "PARAGRAPH", content = "bold", orderIndex = 0, spans = "[[0,4,\"b\"]]")))
    }

    @Test
    fun `export and restore give the same notebook`() = runBlocking {
        fillNotebook()
        val folders = db.folderDao().getAllFolders()
        val notes = db.noteDao().getAllNotesWithTrash()
        val blocks = db.blockDao().getAllBlocks()
        val file = BackupHelper.exportToZip(context, db)
        assertNotNull(file)
        db.noteDao().deleteAll()
        db.folderDao().deleteAll()
        db.blockDao().deleteAll()
        assertTrue(BackupHelper.importFromZip(context, file!!, db))
        assertEquals(folders, db.folderDao().getAllFolders())
        assertEquals(notes, db.noteDao().getAllNotesWithTrash())
        assertEquals(blocks.map { it.copy(id = 0) }, db.blockDao().getAllBlocks().map { it.copy(id = 0) })
    }

    @Test
    fun `merge adds to the notebook even when ids collide`() = runBlocking {
        fillNotebook()
        assertTrue(BackupHelper.importFromZip(context, zip("backup_data.json" to oldBackup), db, ImportMode.MERGE))
        val notes = db.noteDao().getAllNotesWithTrash().associateBy { it.title }
        assertEquals(setOf("mine", "trashed", "poem"), notes.keys)
        assertEquals("bold", db.blockDao().getBlocksForNote(notes.getValue("mine").id).single().content)
        assertEquals("text", db.blockDao().getBlocksForNote(notes.getValue("poem").id).first().content)
    }

    @Test
    fun `replace keeps a copy of the notebook it replaced`() = runBlocking {
        fillNotebook()
        assertTrue(BackupHelper.importFromZip(context, zip("backup_data.json" to oldBackup), db, ImportMode.REPLACE))
        assertEquals(listOf("poem"), db.noteDao().getAllNotesWithTrash().map { it.title })
        assertTrue(BackupHelper.importFromZip(context, BackupHelper.safetyCopy(context), db, ImportMode.REPLACE))
        assertEquals(setOf("mine", "trashed"), db.noteDao().getAllNotesWithTrash().map { it.title }.toSet())
    }

    @Test
    fun `broken or hostile files change nothing`() = runBlocking {
        fillNotebook()
        val bad = listOf(
            zip("backup_data.json" to oldBackup.dropLast(20)),
            zip("other.txt" to "x"),
            zip("backup_data.json" to oldBackup, "../../evil.txt" to "x")
        )
        bad.forEach { assertFalse(BackupHelper.importFromZip(context, it, db)) }
        File(context.cacheDir, "test.zip").writeText("no zip at all")
        assertFalse(BackupHelper.importFromZip(context, File(context.cacheDir, "test.zip"), db))
        assertEquals(2, db.noteDao().getAllNotesWithTrash().size)
        assertEquals(1, db.blockDao().getAllBlocks().size)
    }

    @Test
    fun `notes of the first app are imported with their formatting`() = runBlocking {
        val html = "<div style=\"text-align: center\">سلام <b>دنیا</b><br>خط دوم</div><div><br></div><h1>تیتر</h1>"
        assertTrue(BackupHelper.importFromOldVersion(context, zip("content-root/1.Hafez/2.ghazal" to html, "content-root/1.Hafez/1.first" to "x"), db))
        assertEquals(listOf("Hafez"), db.folderDao().getAllFolders().map { it.name })
        val notes = db.noteDao().getAllNotesWithTrash().sortedBy { it.orderIndex }
        assertEquals(listOf("first", "ghazal"), notes.map { it.title })
        val blocks = db.blockDao().getBlocksForNote(notes[1].id)
        assertEquals("سلام دنیا\nخط دوم", blocks[0].content)
        assertEquals("CENTER", blocks[0].alignment)
        assertTrue(blocks[0].spans!!.contains("\"b\""))
        assertEquals("H1" to "تیتر", blocks[1].type to blocks[1].content)
    }
}
