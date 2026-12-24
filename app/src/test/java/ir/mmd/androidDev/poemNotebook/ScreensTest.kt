package ir.mmd.androidDev.poemNotebook

import android.app.Application
import android.os.Looper
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import ir.mmd.androidDev.poemNotebook.data.database.AppDatabase
import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import ir.mmd.androidDev.poemNotebook.data.database.FolderEntity
import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity
import ir.mmd.androidDev.poemNotebook.ui.theme.AppPalette
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.PoetryViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Walks through the real screens on a filled notebook. With
 * `./gradlew testDebugUnitTest -Proborazzi.test.record=true` it also saves a picture of each one
 * to build/screens.
 */
@OptIn(ExperimentalRoborazziApi::class, ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "fa-w411dp-h891dp-xhdpi")
class ScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private lateinit var db: AppDatabase
    private lateinit var viewModel: PoetryViewModel
    private val dark = mutableStateOf(false)

    private fun resetDatabase() {
        val field = AppDatabase::class.java.getDeclaredField("INSTANCE").apply { isAccessible = true }
        (field.get(null) as AppDatabase?)?.close()
        field.set(null, null)
    }

    @Before
    fun setUp() {
        resetDatabase()
        db = AppDatabase.getDatabase(app)
    }

    @After
    fun tearDown() = resetDatabase()

    private fun fill() = runBlocking {
        val now = 1_782_000_000_000L
        listOf("غزل‌های حافظ" to 0, "رباعیات خیام" to 2, "Robert Frost" to 4).forEachIndexed { i, (name, color) ->
            db.folderDao().insertFolder(FolderEntity(id = i + 1L, name = name, orderIndex = i, color = color, createdAt = now, updatedAt = now))
        }
        db.folderDao().insertFolder(FolderEntity(id = 4, name = "برگزیده", parentId = 1, createdAt = now, updatedAt = now))
        fun note(id: Long, title: String, tags: String, folder: Long? = null, pinned: Boolean = false, favorite: Boolean = false, deleted: Long? = null) =
            NoteEntity(id = id, title = title, folderId = folder, orderIndex = id.toInt() + 5, tags = tags, createdAt = now, updatedAt = now, isPinned = pinned, isFavorite = favorite, deletedAt = deleted)
        listOf(
            note(1, "الا یا ایها الساقی", "حافظ,غزل", pinned = true, favorite = true),
            note(2, "The Road Not Taken", "frost,classic"),
            note(3, "یادداشت سفر شیراز", "سفر"),
            note(4, "بنی آدم", "سعدی,گلستان", favorite = true),
            note(5, "یوسف گمگشته", "حافظ", folder = 1),
            note(6, "شعر کهنه", "", deleted = System.currentTimeMillis() - 86_400_000)
        ).forEach { db.noteDao().insertNote(it) }
        fun block(note: Long, order: Int, type: String, content: String, meta: String? = null, spans: String? = null, alignment: String? = null) =
            BlockEntity(noteId = note, type = type, content = content, orderIndex = order, meta = meta, spans = spans, alignment = alignment)
        db.blockDao().insertBlocks(
            listOf(
                block(1, 0, "VERSE", "الا یا ایها الساقی ادر کأسا و ناولها\nکه عشق آسان نمود اول ولی افتاد مشکل‌ها"),
                block(1, 1, "VERSE", "به بوی نافه‌ای کاخر صبا زان طره بگشاید\nز تاب جعد مشکینش چه خون افتاد در دل‌ها", spans = "[[8,14,\"b\"],[21,24,\"h:amber\"]]"),
                block(1, 2, "VERSE", "مرا در منزل جانان چه امن عیش چون هر دم\nجرس فریاد می‌دارد که بربندید محمل‌ها"),
                block(2, 0, "PARAGRAPH", "Two roads diverged in a yellow wood,\nAnd sorry I could not travel both\nAnd be one traveler, long I stood\nAnd looked down one as far as I could", spans = "[[24,35,\"h:amber\"],[80,92,\"i\"]]"),
                block(3, 0, "H2", "برنامه"),
                block(3, 1, "PARAGRAPH", "سه روز در شیراز، با دوستان و کتاب‌ها.", spans = "[[0,6,\"b\"],[10,15,\"f:teal\"]]"),
                block(3, 2, "CHECKLIST", "آرامگاه حافظ\nبازار وکیل\nباغ ارم", meta = "110"),
                block(3, 3, "CALLOUT", "بلیت قطار را فراموش نکن", meta = "blue"),
                block(3, 4, "NUMBER_LIST", "صبح: ارگ\nعصر: بازار"),
                block(3, 5, "TABLE", "{\"cells\":[[\"روز\",\"جا\"],[\"شنبه\",\"حافظیه\"],[\"یکشنبه\",\"سعدیه\"]]}"),
                block(3, 6, "BLOCKQUOTE", "خوشا شیراز و وضع بی‌مثالش"),
                block(3, 7, "DIVIDER", ""),
                block(3, 8, "CODE", "val city = \"Shiraz\"", meta = "kotlin"),
                block(4, 0, "PARAGRAPH", "بنی آدم اعضای یکدیگرند\nکه در آفرینش ز یک گوهرند\nچو عضوی به درد آورد روزگار\nدگر عضوها را نماند قرار"),
                block(5, 0, "PARAGRAPH", "یوسف گمگشته بازآید به کنعان غم مخور"),
                block(6, 0, "PARAGRAPH", "چیزی")
            )
        )
    }

    private fun start(filled: Boolean = true) {
        if (filled) fill()
        viewModel = PoetryViewModel(app)
        compose.setContent { PoemNotebookApp(viewModel, dark.value) }
        waitFor { viewModel.contents.isLoaded && (!filled || viewModel.contents.notes.isNotEmpty()) }
    }

    private fun waitFor(condition: () -> Boolean) {
        compose.waitUntil(10_000) {
            shadowOf(Looper.getMainLooper()).idle()
            condition()
        }
        compose.waitForIdle()
    }

    private fun waitForTag(tag: String) = compose.waitUntilAtLeastOneExists(hasTestTag(tag), 10_000)

    private fun shot(name: String) {
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/$name.png")
    }

    private fun open(noteId: Long) {
        viewModel.openNoteForEditing(noteId)
        waitForTag("editor_screen")
    }

    @Test
    fun notebook() {
        start()
        shot("notebook")
        dark.value = true
        shot("notebook_dark")
        dark.value = false
        viewModel.setLanguage("en")
        viewModel.changePalette(AppPalette.TURQUOISE)
        shot("notebook_en_turquoise")
        viewModel.navigateIntoFolder(viewModel.contents.folders.first { it.id == 1L })
        waitFor { viewModel.contents.folderId == 1L }
        shot("folder")
    }

    @Test
    fun emptyNotebook() {
        start(filled = false)
        shot("notebook_empty")
    }

    @Test
    fun readingAndEditing() {
        start()
        open(1)
        shot("poem")
        compose.onNodeWithTag("edit_fab").performClick()
        viewModel.editor.focusEnd()
        shot("poem_editing")
        viewModel.stopEditing()
        viewModel.navigateBack()
        open(3)
        shot("note")
        dark.value = true
        shot("note_dark")
        dark.value = false
        compose.onNodeWithTag("edit_fab").performClick()
        viewModel.editor.requestFocus(viewModel.editor.blocks[1].uid, androidx.compose.ui.text.TextRange(0, 6))
        compose.onNodeWithTag("tool_insert").performClick()
        shot("editor_insert")
        compose.onNodeWithTag("tool_color").performClick()
        shot("editor_color")
        compose.onNodeWithTag("tool_block").performClick()
        shot("editor_block")
    }

    @Test
    fun sheets() {
        start()
        open(1)
        compose.onNodeWithTag("share_btn").performClick()
        shot("sheet_share")
        compose.onNodeWithTag("share_image").performClick()
        shot("sheet_share_image")
        androidx.test.espresso.Espresso.pressBack()
        compose.waitForIdle()
        compose.onNodeWithTag("reader_btn").performClick()
        shot("sheet_reader")
        androidx.test.espresso.Espresso.pressBack()
        compose.waitForIdle()
        compose.onNodeWithTag("more_btn").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("action_tags").performClick()
        shot("sheet_tags")
    }

    @Test
    fun settingsAndTrash() {
        start()
        viewModel.navigateToScreen("settings")
        shot("settings")
        dark.value = true
        shot("settings_dark")
        dark.value = false
        viewModel.navigateToScreen("trash")
        waitForTag("trash_screen")
        waitFor { viewModel.trash.value.isNotEmpty() }
        shot("trash")
    }

    @Test
    fun `tapping a tag finds every note that has it`() {
        start()
        viewModel.openSearch()
        shot("search_start")
        compose.onNodeWithTag("search_query_input").performTextInput("#حافظ")
        waitFor { viewModel.searchResults.isNotEmpty() }
        shot("search_tag")
        assertEquals(setOf(1L, 5L), viewModel.searchResults.map { it.note.id }.toSet())
        viewModel.openSearch(tag = "سعدی")
        waitFor { viewModel.searchResults.map { it.note.id } == listOf(4L) }
    }

    @Test
    fun `a new poem is saved as it is typed`() {
        start(filled = false)
        viewModel.createNote()
        waitForTag("editor_screen")
        shot("editor_new")
        compose.onNodeWithTag("editor_note_title").performTextInput("نو")
        viewModel.editor.focusEnd()
        compose.waitForIdle()
        compose.onNodeWithTag("tool_bold").performClick()
        compose.onNodeWithTag("block_input").performTextInput("سطر")
        repeat(2) { compose.onNodeWithTag("block_input").performTextInput("\n") }
        compose.waitForIdle()
        // The cursor has moved on to the new block by itself
        compose.onNode(hasTestTag("block_input") and isFocused()).performTextInput("بعدی")
        viewModel.updateNoteTags(listOf("الف"))
        viewModel.navigateBack()
        waitFor { viewModel.contents.notes.singleOrNull()?.title == "نو" }
        val note = viewModel.contents.notes.single()
        assertEquals("الف", note.tags)
        waitFor { runBlocking { db.blockDao().getBlocksForNote(note.id) }.map { it.content } == listOf("سطر", "بعدی") }
        assertEquals("[[0,3,\"b\"]]", runBlocking { db.blockDao().getBlocksForNote(note.id) }.first().spans)
    }

    @Test
    fun `leaving a new note empty does not keep it`() {
        start(filled = false)
        viewModel.createNote()
        waitForTag("editor_screen")
        viewModel.navigateBack()
        waitFor { runBlocking { db.noteDao().getAllNotesWithTrash() }.isEmpty() }
    }

    @Test
    fun `deleted note can be brought back`() {
        start()
        open(4)
        viewModel.trashNote(4)
        waitFor { viewModel.contents.notes.none { it.id == 4L } }
        shot("trashed_message")
        viewModel.restoreNote(4)
        waitFor { viewModel.contents.notes.any { it.id == 4L } }
        assertNull(runBlocking { db.noteDao().getNoteById(4) }!!.deletedAt)
    }

    @Test
    fun `moving a folder into its own child is refused`() {
        start()
        viewModel.moveFolder(1, 4)
        viewModel.moveFolder(2, 4)
        waitFor { runBlocking { db.folderDao().getFolderById(2) }!!.parentId == 4L }
        assertNull(runBlocking { db.folderDao().getFolderById(1) }!!.parentId)
    }

    @Test
    @Config(qualifiers = "en-w1000dp-h700dp-xhdpi")
    fun tablet() {
        start()
        shot("tablet_notebook")
        open(2)
        shot("tablet_poem")
    }

    @Test
    @Config(qualifiers = "fa-w320dp-h600dp-xhdpi")
    fun smallPhoneWithLargeText() {
        RuntimeEnvironment.setFontScale(1.5f)
        start()
        shot("small_notebook")
        open(1)
        shot("small_poem")
        viewModel.navigateBack()
        viewModel.navigateToScreen("settings")
        shot("small_settings")
    }
}
