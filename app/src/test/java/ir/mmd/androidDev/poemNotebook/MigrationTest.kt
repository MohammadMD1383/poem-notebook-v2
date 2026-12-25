package ir.mmd.androidDev.poemNotebook

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.mmd.androidDev.poemNotebook.data.database.AppDatabase
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** A database written by an older release has to open in this one with every row still there. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** Builds the file exactly as the release with [version] did, from its exported schema. */
    private fun createOldDatabase(version: Int, fill: SQLiteDatabase.() -> Unit) {
        val schema = JSONObject(File("schemas/ir.mmd.androidDev.poemNotebook.data.database.AppDatabase/3.json").readText()).getJSONObject("database")
        val entities = schema.getJSONArray("entities")
        val file = context.getDatabasePath(AppDatabase.NAME).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val name = entity.getString("tableName")
                var sql = entity.getString("createSql").replace("\${TABLE_NAME}", name)
                // The only difference between versions 2 and 3: manual sorting of folders and notes
                if (version == 2 && name != "blocks") sql = sql.replace(", `orderIndex` INTEGER NOT NULL", "")
                db.execSQL(sql)
            }
            db.fill()
            db.version = version
        }
    }

    private fun open() = Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME)
        .addMigrations(*AppDatabase.ALL_MIGRATIONS)
        .build()

    private fun check(order: Int) = runBlocking {
        val db = open()
        val folder = db.folderDao().getAllFolders().single()
        assertEquals("غزل‌ها", folder.name)
        assertEquals(order, folder.orderIndex)
        assertNull(folder.color)

        val note = db.noteDao().getNoteById(7)!!
        assertEquals("الا یا ایها الساقی", note.title)
        assertEquals("حافظ,غزل", note.tags)
        assertEquals(1L, note.folderId)
        assertEquals(1111L, note.createdAt)
        assertEquals(2222L, note.updatedAt)
        assertFalse(note.isPinned)
        assertFalse(note.isFavorite)
        assertNull(note.deletedAt)

        val blocks = db.blockDao().getBlocksForNote(7)
        assertEquals(listOf("PARAGRAPH", "TABLE"), blocks.map { it.type })
        assertEquals("خط یک\nخط دو", blocks[0].content)
        assertEquals("CENTER", blocks[0].alignment)
        assertEquals(true, blocks[0].isRtl)
        assertNull(blocks[0].spans)
        db.close()
    }

    private fun SQLiteDatabase.blocks() {
        execSQL("INSERT INTO blocks (id, noteId, type, content, orderIndex, isRtl, meta, alignment) VALUES (1, 7, 'PARAGRAPH', 'خط یک\nخط دو', 0, 1, NULL, 'CENTER')")
        execSQL("INSERT INTO blocks (id, noteId, type, content, orderIndex, isRtl, meta, alignment) VALUES (2, 7, 'TABLE', '[[\"a\",\"b\"]]', 1, NULL, NULL, NULL)")
    }

    @Test
    fun `version 2 keeps its data`() {
        createOldDatabase(2) {
            execSQL("INSERT INTO folders (id, name, parentId, createdAt, updatedAt) VALUES (1, 'غزل‌ها', NULL, 10, 20)")
            execSQL("INSERT INTO notes (id, title, folderId, tags, createdAt, updatedAt) VALUES (7, 'الا یا ایها الساقی', 1, 'حافظ,غزل', 1111, 2222)")
            blocks()
        }
        check(order = 0)
    }

    @Test
    fun `version 3 keeps its data`() {
        createOldDatabase(3) {
            execSQL("INSERT INTO folders (id, name, parentId, orderIndex, createdAt, updatedAt) VALUES (1, 'غزل‌ها', NULL, 4, 10, 20)")
            execSQL("INSERT INTO notes (id, title, folderId, orderIndex, tags, createdAt, updatedAt) VALUES (7, 'الا یا ایها الساقی', 1, 3, 'حافظ,غزل', 1111, 2222)")
            blocks()
        }
        check(order = 4)
    }
}
