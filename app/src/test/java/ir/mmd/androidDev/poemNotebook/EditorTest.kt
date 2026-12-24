package ir.mmd.androidDev.poemNotebook

import androidx.compose.ui.text.TextRange
import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import ir.mmd.androidDev.poemNotebook.data.model.BlockType
import ir.mmd.androidDev.poemNotebook.data.richtext.InlineMarkdown
import ir.mmd.androidDev.poemNotebook.data.richtext.InlineStyle
import ir.mmd.androidDev.poemNotebook.data.richtext.RichText
import ir.mmd.androidDev.poemNotebook.data.richtext.Span
import ir.mmd.androidDev.poemNotebook.data.utils.MarkdownExporter
import ir.mmd.androidDev.poemNotebook.data.utils.MarkdownParser
import ir.mmd.androidDev.poemNotebook.ui.editor.NoteEditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class) // for org.json
@Config(sdk = [36], application = android.app.Application::class)
class EditorTest {
    private var time = 0L
    private val editor = NoteEditor(clock = { time += 5000; time })

    private fun load(vararg blocks: Pair<String, String>) {
        editor.load(blocks.mapIndexed { i, (type, text) -> BlockEntity(noteId = 1, type = type, content = text, orderIndex = i) })
        editor.focusEnd()
    }

    /** Types like a keyboard does: one character at a time at the cursor of the focused block. */
    private fun type(text: String) = text.forEach { c ->
        val block = editor.focusedBlock!!
        val at = editor.selection
        val new = block.text.replaceRange(at.min, at.max, c.toString())
        editor.onTextChange(block.uid, new, TextRange(at.min + 1))
    }

    private fun state() = editor.blocks.map { it.type to it.text }

    @Test
    fun `two line breaks start a new stanza`() {
        load("PARAGRAPH" to "")
        type("a\nb\n\nc")
        assertEquals(listOf("PARAGRAPH" to "a\nb", "PARAGRAPH" to "c"), state())
    }

    @Test
    fun `markdown habits work`() {
        load("PARAGRAPH" to "")
        type("# Title\nText\n\n- one\ntwo\n\n۳. three")
        assertEquals(
            listOf("H1" to "Title", "PARAGRAPH" to "Text", "BULLET_LIST" to "one\ntwo", "NUMBER_LIST" to "three"),
            state()
        )
        assertEquals("3", editor.blocks.last().meta)
    }

    @Test
    fun `backspace at the start removes the block type and then joins blocks`() {
        load("PARAGRAPH" to "one", "H2" to "two")
        val uid = editor.blocks[1].uid
        assertTrue(editor.onBackspaceAtStart(uid))
        assertEquals("PARAGRAPH", editor.blocks[1].type)
        assertTrue(editor.onBackspaceAtStart(uid))
        assertEquals(listOf("PARAGRAPH" to "onetwo"), state())
        assertEquals(TextRange(3), editor.selection)
    }

    @Test
    fun `backspace never deletes a picture`() {
        load("IMAGE" to "/x.jpg", "PARAGRAPH" to "text")
        editor.onBackspaceAtStart(editor.blocks[1].uid)
        assertEquals(listOf("IMAGE" to "/x.jpg", "PARAGRAPH" to "text"), state())
    }

    @Test
    fun `undo and redo walk through every step`() {
        load("PARAGRAPH" to "")
        type("ab\n\nc")
        val end = state()
        val steps = mutableListOf(end)
        while (editor.canUndo) { editor.undo(); steps += state() }
        assertEquals(listOf("PARAGRAPH" to ""), state())
        while (editor.canRedo) editor.redo()
        assertEquals(end, state())
        assertTrue(steps.size > 3)
    }

    @Test
    fun `style chosen without a selection applies to the next words`() {
        load("PARAGRAPH" to "a ")
        editor.toggleStyle(InlineStyle.BOLD)
        type("bc")
        editor.toggleStyle(InlineStyle.BOLD)
        type("d")
        assertEquals(listOf(Span(2, 4, "b")), editor.blocks[0].rich.spans)
    }

    @Test
    fun `formatting follows its words when text is typed before it and when blocks split`() {
        load("PARAGRAPH" to "hello world")
        editor.onFocused(editor.blocks[0].uid, TextRange(6, 11))
        editor.toggleStyle(InlineStyle.ITALIC)
        editor.onFocused(editor.blocks[0].uid, TextRange(0))
        type("oh ")
        assertEquals(listOf(Span(9, 14, "i")), editor.blocks[0].rich.spans)
        editor.onFocused(editor.blocks[0].uid, TextRange(8))
        type("\n\n")
        assertEquals(listOf("PARAGRAPH" to "oh hello", "PARAGRAPH" to " world"), state())
        assertEquals(listOf(Span(1, 6, "i")), editor.blocks[1].rich.spans)
    }

    @Test
    fun `only one color per letter`() {
        load("PARAGRAPH" to "abc")
        editor.onFocused(editor.blocks[0].uid, TextRange(0, 3))
        editor.toggleStyle(InlineStyle.COLOR + "rose")
        editor.toggleStyle(InlineStyle.COLOR + "blue")
        assertEquals(listOf(Span(0, 3, "f:blue")), editor.blocks[0].rich.spans)
        editor.toggleStyle(InlineStyle.COLOR + "blue")
        assertTrue(editor.blocks[0].rich.spans.isEmpty())
    }

    @Test
    fun `stanza becomes couplets and back without losing a line`() {
        load("PARAGRAPH" to "1\n2\n3\n4\n5")
        val uid = editor.blocks[0].uid
        editor.setType(uid, BlockType.VERSE)
        assertEquals(listOf("VERSE" to "1\n2", "VERSE" to "3\n4", "VERSE" to "5"), state())
        editor.setType(uid, BlockType.PARAGRAPH)
        assertEquals(listOf("PARAGRAPH" to "1\n2\n3\n4\n5"), state())
    }

    @Test
    fun `writing a couplet moves from half to half`() {
        load("VERSE" to "")
        val uid = editor.blocks[0].uid
        editor.onVerseChange(uid, 0, "a", TextRange(1))
        editor.onVerseChange(uid, 0, "a\n", TextRange(2))
        editor.onVerseChange(uid, 1, "b", TextRange(1))
        assertEquals(listOf("VERSE" to "a\nb"), state())
        editor.onVerseChange(uid, 1, "b\n", TextRange(2))
        assertEquals(listOf("VERSE" to "a\nb", "VERSE" to ""), state())
        // Enter on an empty couplet ends the poem
        editor.onVerseChange(editor.focusedUid!!, 1, "\n", TextRange(1))
        assertEquals(listOf("VERSE" to "a\nb", "PARAGRAPH" to ""), state())
    }

    @Test
    fun `a pasted poem fills as many couplets as it needs`() {
        load("VERSE" to "")
        editor.onVerseChange(editor.blocks[0].uid, 0, "1\n2\n3\n4", TextRange(7))
        assertEquals(listOf("VERSE" to "1\n2", "VERSE" to "3\n4"), state())
    }

    @Test
    fun `ticks stay with their line`() {
        load("CHECKLIST" to "a\nb")
        val uid = editor.blocks[0].uid
        editor.toggleCheck(uid, 1)
        assertTrue(editor.isChecked(editor.blocks[0], 1))
        editor.onTextChange(uid, "new\na\nb", TextRange(4))
        assertEquals("001", editor.blocks[0].meta)
        editor.onTextChange(uid, "new\nb", TextRange(4))
        assertEquals("01", editor.blocks[0].meta)
    }

    @Test
    fun `text of older versions is kept exactly`() {
        val old = "خط **پررنگ** و\n\n  فاصله "
        load("PARAGRAPH" to old)
        assertEquals(old, editor.toEntities(1).single().content)
        assertTrue(editor.hasMarkdownSymbols)
        editor.convertMarkdownSymbols()
        assertEquals("خط پررنگ و\n\n  فاصله ", editor.blocks[0].text)
        assertFalse(editor.hasMarkdownSymbols)
        editor.undo()
        assertEquals(old, editor.blocks[0].text)
    }

    @Test
    fun `inline markdown round trip`() {
        val rich = RichText("one two three", listOf(Span(0, 7, "b"), Span(4, 7, "i"), Span(8, 13, "a:https://x.org"), Span(8, 13, "s")))
        assertEquals(rich, InlineMarkdown.parse(InlineMarkdown.render(rich)))
        // Overlapping styles and trailing spaces need rearranged markers, the look stays the same
        val messy = RichText("one two three", listOf(Span(0, 7, "b"), Span(4, 13, "i"), Span(8, 10, "u")))
        val back = InlineMarkdown.parse(InlineMarkdown.render(messy))
        assertEquals(messy.text, back.text)
        messy.text.indices.filter { messy.text[it] != ' ' }.forEach { assertEquals(messy.stylesAt(it, it + 1), back.stylesAt(it, it + 1)) }
        assertEquals("**one** two", InlineMarkdown.render(RichText("one two", listOf(Span(0, 4, "b")))))
        assertEquals("2 * 3 * 4 snake_case_name", InlineMarkdown.parse("2 * 3 * 4 snake_case_name").text)
    }

    @Test
    fun `every block type survives a markdown round trip`() {
        val blocks = listOf(
            BlockEntity(noteId = 0, type = "H1", content = "Big", orderIndex = 0),
            BlockEntity(noteId = 0, type = "PARAGRAPH", content = "a\nb", orderIndex = 1),
            BlockEntity(noteId = 0, type = "BULLET_LIST", content = "x\ny", orderIndex = 2),
            BlockEntity(noteId = 0, type = "NUMBER_LIST", content = "x\ny", orderIndex = 3, meta = "4"),
            BlockEntity(noteId = 0, type = "CHECKLIST", content = "x\ny", orderIndex = 4, meta = "01"),
            BlockEntity(noteId = 0, type = "BLOCKQUOTE", content = "q\nr", orderIndex = 5),
            BlockEntity(noteId = 0, type = "CODE", content = "if (a) {\n\n  # b\n}", orderIndex = 6, meta = "kotlin"),
            BlockEntity(noteId = 0, type = "TABLE", content = "{\"cells\":[[\"a\",\"b|c\"],[\"1\",\"2\"]]}", orderIndex = 7),
            BlockEntity(noteId = 0, type = "DIVIDER", content = "", orderIndex = 8)
        )
        val document = MarkdownParser.parseDocument(MarkdownExporter.getAsMarkdownString("The title", "a,b", blocks))
        assertEquals("The title", document.title)
        assertEquals(listOf("a", "b"), document.tags)
        val parsed = document.blocks
        assertEquals(blocks.map { Triple(it.type, it.content, it.meta) }, parsed.map { Triple(it.type, it.content, it.meta) })
    }
}
