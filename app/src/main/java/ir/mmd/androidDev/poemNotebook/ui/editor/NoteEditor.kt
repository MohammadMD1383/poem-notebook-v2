package ir.mmd.androidDev.poemNotebook.ui.editor

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import ir.mmd.androidDev.poemNotebook.data.model.BlockType
import ir.mmd.androidDev.poemNotebook.data.richtext.InlineMarkdown
import ir.mmd.androidDev.poemNotebook.data.richtext.InlineStyle
import ir.mmd.androidDev.poemNotebook.data.richtext.RichText
import ir.mmd.androidDev.poemNotebook.data.richtext.SpanCodec
import ir.mmd.androidDev.poemNotebook.data.richtext.TextChange
import ir.mmd.androidDev.poemNotebook.data.utils.TableCodec
import ir.mmd.androidDev.poemNotebook.data.utils.TextNormalizer

/** One block on screen. [uid] stays the same while the block is edited, moved or changes type. */
data class EditorBlock(
    val uid: Long,
    val type: String,
    val rich: RichText,
    val meta: String? = null,
    val isRtl: Boolean? = null,
    val alignment: String? = null
) {
    val text: String get() = rich.text

    fun isRtl(default: Boolean): Boolean {
        val written = when (type) {
            BlockType.TABLE -> TableCodec.decodeOrNull(text)?.flatten()?.joinToString(" ").orEmpty()
            BlockType.IMAGE -> meta.orEmpty()
            else -> text
        }
        return isRtl ?: TextNormalizer.isRtl(written) ?: default
    }
}

/** Asks the field that shows [uid] to take the cursor. A new token makes a repeated request count. */
data class FocusRequest(val uid: Long, val selection: TextRange, val token: Long)

/**
 * The document being edited and everything that can be done to it. Holds no Android types, so the
 * editing rules are covered by plain unit tests.
 */
@Stable
class NoteEditor(
    private val onChanged: () -> Unit = {},
    private val clock: () -> Long = System::currentTimeMillis
) {
    private data class Snapshot(val blocks: List<EditorBlock>, val uid: Long?, val selection: TextRange)

    private var nextUid = 1L
    private var nextToken = 1L

    var blocks by mutableStateOf<List<EditorBlock>>(emptyList())
        private set
    var focusedUid by mutableStateOf<Long?>(null)
        private set
    var selection by mutableStateOf(TextRange.Zero)
        private set
    var focusRequest by mutableStateOf<FocusRequest?>(null)
        private set

    /** Styles chosen with nothing selected: they apply to what is typed next. */
    private var pendingStyles by mutableStateOf<Set<String>?>(null)

    private var undoStack by mutableStateOf<List<Snapshot>>(emptyList())
    private var redoStack by mutableStateOf<List<Snapshot>>(emptyList())
    private var lastEdit: Pair<Long, Long>? = null // block uid and time of the last typed character

    val canUndo by derivedStateOf { undoStack.isNotEmpty() }
    val canRedo by derivedStateOf { redoStack.isNotEmpty() }
    val focusedBlock by derivedStateOf { blocks.firstOrNull { it.uid == focusedUid } }
    val activeStyles by derivedStateOf {
        val block = focusedBlock
        when {
            block == null || !BlockType.isRich(block.type) -> emptySet()
            else -> pendingStyles ?: block.rich.stylesAt(selection.min, selection.max)
        }
    }

    // --- Loading and saving ---

    fun load(entities: List<BlockEntity>) {
        blocks = entities.map { it.toEditorBlock() }.ifEmpty { listOf(newBlock(BlockType.PARAGRAPH)) }
        focusedUid = null
        focusRequest = null
        selection = TextRange.Zero
        pendingStyles = null
        undoStack = emptyList()
        redoStack = emptyList()
        lastEdit = null
    }

    fun toEntities(noteId: Long): List<BlockEntity> = blocks.mapIndexed { index, b ->
        BlockEntity(
            noteId = noteId,
            type = b.type,
            content = b.text,
            orderIndex = index,
            isRtl = b.isRtl,
            meta = b.meta,
            alignment = b.alignment,
            spans = SpanCodec.encode(b.rich.spans)
        )
    }

    val isEmpty: Boolean
        get() = blocks.all { BlockType.isText(it.type) && it.text.isBlank() }

    private fun BlockEntity.toEditorBlock() = EditorBlock(
        uid = nextUid++,
        type = type,
        rich = RichText(content, SpanCodec.decode(spans, content.length)),
        meta = meta,
        isRtl = isRtl,
        alignment = alignment
    )

    private fun newBlock(type: String, rich: RichText = RichText(""), like: EditorBlock? = null, meta: String? = null) =
        EditorBlock(nextUid++, type, rich, meta, like?.isRtl, like?.alignment)

    // --- Focus ---

    fun onFocused(uid: Long, selection: TextRange) {
        if (focusedUid != uid) pendingStyles = null
        focusedUid = uid
        this.selection = selection
    }

    fun clearFocus() {
        focusedUid = null
        focusRequest = null
        pendingStyles = null
    }

    fun consumeFocusRequest(token: Long) {
        if (focusRequest?.token == token) focusRequest = null
    }

    fun requestFocus(uid: Long, selection: TextRange) {
        focusedUid = uid
        this.selection = selection
        focusRequest = FocusRequest(uid, selection, nextToken++)
    }

    fun focusEnd() {
        val last = blocks.lastOrNull() ?: return
        if (BlockType.isText(last.type)) requestFocus(last.uid, TextRange(last.text.length))
        else insertAfter(last.uid, newBlock(BlockType.PARAGRAPH))
    }

    // --- Undo ---

    private fun snapshot() = Snapshot(blocks, focusedUid, selection)

    private fun remember() {
        undoStack = (undoStack + snapshot()).takeLast(100)
        redoStack = emptyList()
        lastEdit = null
    }

    fun undo() = travel(from = undoStack, setFrom = { undoStack = it }, push = { redoStack = redoStack + it })

    fun redo() = travel(from = redoStack, setFrom = { redoStack = it }, push = { undoStack = undoStack + it })

    private fun travel(from: List<Snapshot>, setFrom: (List<Snapshot>) -> Unit, push: (Snapshot) -> Unit) {
        val target = from.lastOrNull() ?: return
        push(snapshot())
        setFrom(from.dropLast(1))
        blocks = target.blocks
        pendingStyles = null
        lastEdit = null
        val block = blocks.firstOrNull { it.uid == target.uid }
        if (block != null && BlockType.isText(block.type)) {
            requestFocus(block.uid, TextRange(minOf(target.selection.end, block.text.length)))
        } else {
            clearFocus()
        }
        onChanged()
    }

    private fun commit(newBlocks: List<EditorBlock>) {
        blocks = newBlocks.ifEmpty { listOf(newBlock(BlockType.PARAGRAPH)) }
        onChanged()
    }

    private fun indexOf(uid: Long) = blocks.indexOfFirst { it.uid == uid }

    private fun replace(uid: Long, vararg with: EditorBlock): List<EditorBlock> =
        blocks.flatMap { if (it.uid == uid) with.asList() else listOf(it) }

    private fun insertAfter(uid: Long?, block: EditorBlock) {
        remember()
        val index = uid?.let(::indexOf)?.takeIf { it >= 0 } ?: blocks.lastIndex
        commit(blocks.take(index + 1) + block + blocks.drop(index + 1))
        requestFocus(block.uid, TextRange.Zero)
    }

    // --- Typing ---

    /**
     * The field of block [uid] now holds [newText]. Offsets count from the start of the block's text.
     * The result may differ from what was typed, for example when Enter splits the block.
     */
    fun onTextChange(uid: Long, newText: String, newSelection: TextRange) {
        val block = blocks.firstOrNull { it.uid == uid } ?: return
        if (newText == block.text) {
            if (newSelection != selection || focusedUid != uid) pendingStyles = null
            focusedUid = uid
            selection = newSelection
            return
        }
        val change = TextChange.between(block.text, newText, newSelection.end)
        val inserted = newText.substring(change.start, change.start + change.inserted)
        val time = clock()
        // A burst of typing in one block is one undo step
        val continues = lastEdit?.let { (id, at) -> id == uid && time - at < 1200 } == true && '\n' !in inserted
        if (!continues) remember()

        val typed = pendingStyles
        focusedUid = uid
        val rich = if (BlockType.isRich(block.type)) block.rich.edit(newText, change, typed) else RichText(newText)
        val edited = block.copy(rich = rich, meta = metaAfter(block, change, inserted))
        selection = newSelection
        if (change.inserted > 0) pendingStyles = null
        lastEdit = uid to time

        if (inserted == "\n" && onEnter(edited, change.start)) return
        if ('\n' in inserted && onPastedLines(edited, change)) return
        if (change.inserted == 1 && onShortcut(edited)) return
        commit(replace(uid, edited))
    }

    /** Keeps each checklist tick on its own line while lines come and go. */
    private fun metaAfter(block: EditorBlock, change: TextChange, inserted: String): String? {
        if (block.type != BlockType.CHECKLIST) return block.meta
        val flags = checks(block)
        val firstLine = block.text.substring(0, change.start).count { it == '\n' }
        val removedText = block.text.substring(change.start, change.start + change.removed)
        val removed = removedText.count { it == '\n' }
        val added = inserted.count { it == '\n' }
        val atLineStart = change.start == 0 || block.text[change.start - 1] == '\n'
        val keep = if (atLineStart && (removed == 0 || removedText.endsWith('\n'))) firstLine else firstLine + 1
        return flags.take(keep) + "0".repeat(added) + flags.drop(keep + removed)
    }

    private fun checks(block: EditorBlock): String {
        val lines = block.text.count { it == '\n' } + 1
        return block.meta.orEmpty().filter { it == '0' || it == '1' }.take(lines).padEnd(lines, '0')
    }

    fun isChecked(block: EditorBlock, line: Int): Boolean = checks(block).getOrNull(line) == '1'

    /** Handles a typed line break at [at]. Returns false when it should simply stay in the text. */
    private fun onEnter(block: EditorBlock, at: Int): Boolean {
        val before = block.rich.slice(0, at)
        val after = block.rich.slice(at + 1, block.text.length)
        when (block.type) {
            BlockType.CODE -> return false

            in BlockType.HEADINGS -> {
                // Enter at the very start makes room above; anywhere else the rest becomes normal text
                val next = if (before.text.isEmpty()) newBlock(block.type, after, block) else newBlock(BlockType.PARAGRAPH, after, block)
                val first = if (before.text.isEmpty()) block.copy(type = BlockType.PARAGRAPH, rich = before) else block.copy(rich = before)
                commit(replace(block.uid, first, next))
                requestFocus(next.uid, TextRange.Zero)
                return true
            }

            in BlockType.LISTS -> {
                val lineIsEmpty = before.text.isEmpty() || before.text.endsWith("\n")
                val restOfLineEmpty = after.text.isEmpty() || after.text.startsWith("\n")
                if (!lineIsEmpty || !restOfLineEmpty) return false
                // Enter on an empty item leaves the list
                val items = before.text.count { it == '\n' }
                val flags = checks(block)
                val paragraph = newBlock(BlockType.PARAGRAPH, like = block)
                val out = mutableListOf<EditorBlock>()
                if (items > 0) {
                    out += block.copy(rich = before.slice(0, before.text.length - 1), meta = headMeta(block, flags, items))
                }
                out += paragraph
                if (after.text.length > 1) {
                    out += newBlock(block.type, after.slice(1, after.text.length), block, tailMeta(block, flags, items + 2, items))
                }
                commit(replace(block.uid, *out.toTypedArray()))
                requestFocus(paragraph.uid, TextRange.Zero)
                return true
            }

            else -> {
                // A second Enter in a row ends the stanza and starts a new block
                if (before.text.isNotEmpty() && !before.text.endsWith("\n")) return false
                if (before.text.isEmpty() && block.type == BlockType.PARAGRAPH && after.text.isNotEmpty()) {
                    val above = newBlock(BlockType.PARAGRAPH, like = block)
                    commit(replace(block.uid, above, block.copy(rich = after)))
                    requestFocus(block.uid, TextRange.Zero)
                    return true
                }
                val next = newBlock(BlockType.PARAGRAPH, after, block)
                val head = before.slice(0, maxOf(0, before.text.length - 1))
                val first = block.copy(rich = head)
                if (head.text.isEmpty() && block.type != BlockType.PARAGRAPH) commit(replace(block.uid, next))
                else commit(replace(block.uid, first, next))
                requestFocus(next.uid, TextRange.Zero)
                return true
            }
        }
    }

    private fun headMeta(block: EditorBlock, flags: String, lines: Int): String? =
        if (block.type == BlockType.CHECKLIST) flags.take(lines) else block.meta

    private fun tailMeta(block: EditorBlock, flags: String, from: Int, itemsBefore: Int): String? = when (block.type) {
        BlockType.CHECKLIST -> flags.drop(from)
        BlockType.NUMBER_LIST -> ((block.meta?.toIntOrNull() ?: 1) + itemsBefore).toString()
        else -> null
    }

    /** A heading holds one line: further pasted lines continue as normal text below it. */
    private fun onPastedLines(block: EditorBlock, change: TextChange): Boolean {
        if (block.type !in BlockType.HEADINGS) return false
        val lineEnd = block.text.indexOf('\n')
        val rest = newBlock(BlockType.PARAGRAPH, block.rich.slice(lineEnd + 1, block.text.length), block)
        commit(replace(block.uid, block.copy(rich = block.rich.slice(0, lineEnd)), rest))
        requestFocus(rest.uid, TextRange((change.start + change.inserted - lineEnd - 1).coerceIn(0, rest.text.length)))
        return true
    }

    /** Markdown habits: "# ", "- ", "1. ", "[] ", "> " at the start of a paragraph, and "---". */
    private fun onShortcut(block: EditorBlock): Boolean {
        if (block.type != BlockType.PARAGRAPH) return false
        val typed = block.text.substring(0, selection.end)
        if (typed == "---" && block.text == "---") {
            val next = newBlock(BlockType.PARAGRAPH, like = block)
            commit(replace(block.uid, block.copy(type = BlockType.DIVIDER, rich = RichText("")), next))
            requestFocus(next.uid, TextRange.Zero)
            return true
        }
        if (!typed.endsWith(" ")) return false
        val number = Regex("([0-9۰-۹]{1,4})[.)-] ").matchEntire(typed)
        val type = when (typed) {
            "# " -> BlockType.H1
            "## " -> BlockType.H2
            "### " -> BlockType.H3
            "- ", "* " -> BlockType.BULLET_LIST
            "[] ", "[ ] " -> BlockType.CHECKLIST
            "> " -> BlockType.BLOCKQUOTE
            else -> if (number != null) BlockType.NUMBER_LIST else return false
        }
        val changed = block.copy(
            type = type,
            rich = block.rich.slice(typed.length, block.text.length),
            meta = number?.let { TextNormalizer.fold(it.groupValues[1]) }
        )
        commit(splitForType(changed).let { replace(block.uid, *it.toTypedArray()) })
        requestFocus(block.uid, TextRange.Zero)
        return true
    }

    /** Backspace with the cursor before the first character. Returns false when there is nothing to do. */
    fun onBackspaceAtStart(uid: Long): Boolean {
        val index = indexOf(uid)
        val block = blocks.getOrNull(index) ?: return false
        if (BlockType.isText(block.type) && block.type != BlockType.PARAGRAPH) {
            remember()
            commit(replace(uid, block.copy(type = BlockType.PARAGRAPH, meta = null)))
            requestFocus(uid, TextRange.Zero)
            return true
        }
        val previous = blocks.getOrNull(index - 1) ?: return false
        remember()
        when {
            previous.type == BlockType.DIVIDER || (BlockType.isText(previous.type) && previous.text.isEmpty()) -> {
                commit(blocks.filter { it.uid != previous.uid })
                requestFocus(uid, TextRange.Zero)
            }
            !BlockType.isText(previous.type) -> {
                // Never swallow a picture or table: only drop the empty line below it
                if (block.text.isEmpty()) commit(blocks.filter { it.uid != uid })
                clearFocus()
                focusedUid = previous.uid
            }
            else -> {
                val at = previous.text.length
                val merged = previous.copy(
                    rich = if (BlockType.isRich(previous.type)) previous.rich + block.rich else RichText(previous.text + block.text)
                )
                commit(blocks.filter { it.uid != uid }.map { if (it.uid == previous.uid) merged else it })
                requestFocus(previous.uid, TextRange(at))
            }
        }
        return true
    }

    // --- Couplets ---

    /** The two hemistichs of a couplet as offsets into its text: end of the first, start of the second. */
    fun verseBreak(block: EditorBlock): Pair<Int, Int> {
        val at = block.text.indexOf('\n')
        return if (at < 0) block.text.length to block.text.length else at to at + 1
    }

    /** One hemistich changed. [part] is 0 or 1, and [newSelection] counts from the start of that part. */
    fun onVerseChange(uid: Long, part: Int, newPart: String, newSelection: TextRange) {
        val block = blocks.firstOrNull { it.uid == uid } ?: return
        val (firstEnd, secondStart) = verseBreak(block)
        val offset = if (part == 0) 0 else firstEnd + 1
        val shifted = TextRange(offset + newSelection.start, offset + newSelection.end)
        val current = if (part == 0) block.text.substring(0, firstEnd) else block.text.substring(secondStart)
        if (newPart == current) {
            if (shifted != selection || focusedUid != uid) pendingStyles = null
            focusedUid = uid
            selection = shifted
            return
        }
        if ('\n' !in newPart) {
            // Writing in the second half of a block that has no line break yet creates it
            if (part == 1 && firstEnd == secondStart) {
                blocks = replace(uid, block.copy(rich = block.rich + RichText("\n")))
            }
            val base = blocks.first { it.uid == uid }.text
            val text = if (part == 0) newPart + base.substring(firstEnd) else base.substring(0, firstEnd + 1) + newPart
            onTextChange(uid, text, shifted)
            return
        }

        val typedEnter = newPart.count { it == '\n' } == 1 && newPart.replace("\n", "") == current
        if (typedEnter) {
            val at = newPart.indexOf('\n')
            if (part == 0 && at == newPart.length - 1) {
                requestFocus(uid, TextRange(maxOf(block.text.length, firstEnd + 1)))
                return
            }
            if (part == 1 && at == newPart.length - 1) {
                remember()
                if (block.text.isBlank()) {
                    commit(replace(uid, block.copy(type = BlockType.PARAGRAPH, rich = RichText(""))))
                    requestFocus(uid, TextRange.Zero)
                } else {
                    val next = newBlock(BlockType.VERSE, like = block)
                    commit(replace(uid, block, next))
                    requestFocus(next.uid, TextRange.Zero)
                }
                return
            }
        }
        // Several lines at once: deal them out over as many couplets as needed
        remember()
        val whole = if (part == 0) newPart + "\n" + block.text.substring(secondStart) else block.text.substring(0, firstEnd) + "\n" + newPart
        val all = couplets(RichText(whole.trimEnd('\n')), block)
        commit(replace(uid, *all.toTypedArray()))
        requestFocus(all.last().uid, TextRange(all.last().text.length))
    }

    fun onVerseBackspaceAtStart(uid: Long, part: Int): Boolean {
        val block = blocks.firstOrNull { it.uid == uid } ?: return false
        if (part == 1) {
            requestFocus(uid, TextRange(verseBreak(block).first))
            return true
        }
        return onBackspaceAtStart(uid)
    }

    /** Pairs up the lines of a text, two hemistichs to a couplet. Keeps [like]'s uid on the first one. */
    private fun couplets(rich: RichText, like: EditorBlock): List<EditorBlock> {
        val parts = mutableListOf<RichText>()
        var offset = 0
        rich.text.split("\n").forEach { line ->
            if (line.isNotBlank()) parts += rich.slice(offset, offset + line.length)
            offset += line.length + 1
        }
        if (parts.isEmpty()) return listOf(like.copy(type = BlockType.VERSE, rich = RichText(""), meta = null))
        return parts.chunked(2).mapIndexed { i, pair ->
            val text = if (pair.size == 2) pair[0] + RichText("\n") + pair[1] else pair[0]
            if (i == 0) like.copy(type = BlockType.VERSE, rich = text, meta = null, alignment = null)
            else newBlock(BlockType.VERSE, text).copy(isRtl = like.isRtl)
        }
    }

    // --- Block commands ---

    fun setType(uid: Long, type: String) {
        val block = blocks.firstOrNull { it.uid == uid } ?: return
        if (block.type == type || !BlockType.isText(block.type) || !BlockType.isText(type)) return
        remember()
        val cursor = selection
        // Neighbouring couplets go back to being one stanza
        if (block.type == BlockType.VERSE) {
            val index = indexOf(uid)
            var first = index
            var last = index
            while (blocks.getOrNull(first - 1)?.type == BlockType.VERSE) first--
            while (blocks.getOrNull(last + 1)?.type == BlockType.VERSE) last++
            val joined = blocks.subList(first, last + 1).map { it.rich }.reduce { a, b -> a + RichText("\n") + b }
            val result = splitForType(block.copy(type = type, rich = joined, meta = null))
            commit(blocks.take(first) + result + blocks.drop(last + 1))
            requestFocus(uid, TextRange(blocks.first { it.uid == uid }.text.length))
            return
        }
        val result = splitForType(block.copy(type = type, meta = null))
        commit(replace(uid, *result.toTypedArray()))
        val length = result.first().text.length
        requestFocus(uid, TextRange(cursor.start.coerceAtMost(length), cursor.end.coerceAtMost(length)))
    }

    /** Fits text to block types that hold a limited number of lines, without losing any of it. */
    private fun splitForType(block: EditorBlock): List<EditorBlock> = when (block.type) {
        BlockType.VERSE -> couplets(block.rich, block)
        in BlockType.HEADINGS -> {
            val at = block.text.indexOf('\n')
            if (at < 0) listOf(block) else listOf(
                block.copy(rich = block.rich.slice(0, at)),
                newBlock(BlockType.PARAGRAPH, block.rich.slice(at + 1, block.text.length), block)
            )
        }
        BlockType.CODE -> listOf(block.copy(rich = RichText(block.text), alignment = null))
        else -> listOf(block)
    }

    /** Adds a block below the cursor, or turns the current empty line into it. */
    fun insertBlock(type: String, content: String = "", meta: String? = null) {
        val current = focusedBlock
        val block = newBlock(type, RichText(if (type == BlockType.TABLE && content.isEmpty()) TableCodec.encode(TableCodec.EMPTY) else content), meta = meta)
        val index = if (current != null) indexOf(current.uid) else blocks.lastIndex
        val replaces = blocks.getOrNull(index)?.let { it.type == BlockType.PARAGRAPH && it.text.isEmpty() } == true
        remember()
        val head = blocks.take(if (replaces) index else index + 1)
        val tail = blocks.drop(index + 1)
        if (BlockType.isText(type)) {
            commit(head + block + tail)
            requestFocus(block.uid, TextRange(block.text.length))
        } else {
            // Leave a line to keep writing on
            val next = tail.firstOrNull()?.takeIf { BlockType.isText(it.type) } ?: newBlock(BlockType.PARAGRAPH)
            commit(head + block + (if (next === tail.firstOrNull()) tail else listOf(next) + tail))
            if (type == BlockType.TABLE) {
                clearFocus()
                focusedUid = block.uid
            } else {
                requestFocus(next.uid, TextRange.Zero)
            }
        }
    }

    fun deleteBlock(uid: Long) {
        val index = indexOf(uid)
        if (index < 0) return
        remember()
        commit(blocks.filter { it.uid != uid })
        clearFocus()
    }

    fun duplicateBlock(uid: Long) {
        val block = blocks.firstOrNull { it.uid == uid } ?: return
        remember()
        commit(replace(uid, block, block.copy(uid = nextUid++)))
    }

    fun moveBlock(uid: Long, delta: Int) {
        val from = indexOf(uid)
        val to = from + delta
        if (from < 0 || to !in blocks.indices) return
        remember()
        commit(blocks.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun canMove(uid: Long, delta: Int): Boolean = indexOf(uid).let { it >= 0 && it + delta in blocks.indices }

    fun setAlignment(uid: Long, alignment: String?) = update(uid) { it.copy(alignment = alignment) }

    fun setDirection(uid: Long, isRtl: Boolean?) = update(uid) { it.copy(isRtl = isRtl) }

    fun setMeta(uid: Long, meta: String?) = update(uid) { it.copy(meta = meta) }

    fun setContent(uid: Long, content: String) = update(uid) { it.copy(rich = RichText(content)) }

    fun toggleCheck(uid: Long, line: Int) = update(uid) { block ->
        val flags = checks(block).toCharArray()
        if (line !in flags.indices) return@update block
        flags[line] = if (flags[line] == '1') '0' else '1'
        block.copy(meta = String(flags))
    }

    private fun update(uid: Long, change: (EditorBlock) -> EditorBlock) {
        val block = blocks.firstOrNull { it.uid == uid } ?: return
        val changed = change(block)
        if (changed == block) return
        val time = clock()
        val continues = lastEdit?.let { (id, at) -> id == uid && time - at < 1200 } == true
        if (!continues) remember()
        lastEdit = uid to time
        commit(replace(uid, changed))
    }

    // --- Inline formatting ---

    /** With text selected this changes the selection, otherwise it sets the style for what comes next. */
    fun toggleStyle(style: String) {
        val block = focusedBlock ?: return
        if (!BlockType.isRich(block.type)) return
        if (selection.collapsed) {
            val current = activeStyles
            val group = InlineStyle.group(style)
            pendingStyles = if (style in current) current - style
            else current.filterNot { InlineStyle.group(it) == group }.toSet() + style
            return
        }
        applyRich(block, block.rich.toggle(selection.min, selection.max, style))
    }

    fun setLink(url: String?) {
        val block = focusedBlock ?: return
        if (!BlockType.isRich(block.type)) return
        var from = selection.min
        var to = selection.max
        if (selection.collapsed) {
            // Without a selection, work on the link under the cursor
            val existing = block.rich.spans.firstOrNull { it.style.startsWith(InlineStyle.LINK) && from in it.start..it.end } ?: return
            from = existing.start
            to = existing.end
        }
        applyRich(
            block,
            if (url.isNullOrBlank()) block.rich.clear(from, to, InlineStyle.LINK)
            else block.rich.apply(from, to, InlineStyle.LINK + url.trim())
        )
    }

    fun clearFormatting() {
        val block = focusedBlock ?: return
        if (selection.collapsed) pendingStyles = emptySet()
        else applyRich(block, block.rich.clear(selection.min, selection.max))
    }

    private fun applyRich(block: EditorBlock, rich: RichText) {
        if (rich == block.rich) return
        remember()
        commit(replace(block.uid, block.copy(rich = rich)))
    }

    // --- Markdown symbols left in the text by older versions ---

    val hasMarkdownSymbols by derivedStateOf {
        blocks.any { BlockType.isRich(it.type) && it.rich.spans.isEmpty() && InlineMarkdown.looksFormatted(it.text) }
    }

    fun convertMarkdownSymbols() {
        remember()
        commit(blocks.map {
            if (BlockType.isRich(it.type) && it.rich.spans.isEmpty()) it.copy(rich = InlineMarkdown.parse(it.text)) else it
        })
        clearFocus()
    }
}
