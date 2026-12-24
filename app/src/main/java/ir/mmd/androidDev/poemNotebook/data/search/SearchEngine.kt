package ir.mmd.androidDev.poemNotebook.data.search

import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import ir.mmd.androidDev.poemNotebook.data.database.FolderEntity
import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity
import ir.mmd.androidDev.poemNotebook.data.model.BlockType
import ir.mmd.androidDev.poemNotebook.data.model.SearchResultItem
import ir.mmd.androidDev.poemNotebook.data.utils.MarkdownExporter
import ir.mmd.androidDev.poemNotebook.data.utils.TableCodec
import ir.mmd.androidDev.poemNotebook.data.utils.Tags
import ir.mmd.androidDev.poemNotebook.data.utils.TextNormalizer

data class SearchRequest(
    val query: String = "",
    val tag: String = "",
    val folderId: Long? = null,
    val type: String = "", // "", TEXT, VERSE, CHECKLIST, TABLE, IMAGE, CODE
    val isRegex: Boolean = false,
    val favoritesOnly: Boolean = false,
    val inTitle: Boolean = true,
    val inContent: Boolean = true,
    val inCaptions: Boolean = true,
    val inTags: Boolean = true
) {
    val hasFilters: Boolean get() = tag.isNotBlank() || folderId != null || type.isNotBlank() || favoritesOnly
    val isBlank: Boolean get() = query.isBlank() && !hasFilters
}

/** Pure search over an in-memory snapshot of the notebook. */
object SearchEngine {
    private const val CONTEXT = 48

    /**
     * Every word must be found somewhere in the note. A word written as #word only looks at tags.
     */
    fun search(
        request: SearchRequest,
        notes: List<NoteEntity>,
        blocksByNote: Map<Long, List<BlockEntity>>,
        folders: List<FolderEntity>
    ): List<SearchResultItem> {
        if (request.isBlank) return emptyList()
        val foldersById = folders.associateBy { it.id }
        val allowedFolders = request.folderId?.let { withDescendants(it, folders) }
        val regex = if (request.isRegex && request.query.isNotBlank()) compile(request.query) else null
        val words = if (regex != null || request.query.isBlank()) emptyList() else request.query.trim().split(Regex("\\s+"))
        // A bare "#" is a tag still being typed: it filters nothing yet
        val tagWords = words.filter { it.startsWith("#") }.map { TextNormalizer.fold(Tags.clean(it)) }.filter { it.isNotEmpty() }
        val textWords = words.filterNot { it.startsWith("#") }.map { TextNormalizer.fold(it) }.filter { it.isNotEmpty() }
        val phrase = textWords.joinToString(" ")

        fun find(text: String): List<IntRange> = when {
            text.isEmpty() -> emptyList()
            regex != null -> regex.findAll(text).map { it.range }.filter { !it.isEmpty() }.toList()
            else -> findWords(text, textWords, phrase)
        }

        return notes.mapNotNull { note ->
            if (note.deletedAt != null) return@mapNotNull null
            if (allowedFolders != null && note.folderId !in allowedFolders) return@mapNotNull null
            if (request.favoritesOnly && !note.isFavorite) return@mapNotNull null
            val tags = Tags.parse(note.tags)
            if (request.tag.isNotBlank() && tags.none { Tags.same(it, request.tag) }) return@mapNotNull null
            val blocks = blocksByNote[note.id].orEmpty()
            if (request.type.isNotBlank() && blocks.none { matchesType(it, request.type) }) return@mapNotNull null

            val foldedTags = tags.associateWith { TextNormalizer.fold(it) }
            if (!tagWords.all { word -> foldedTags.values.any { it.contains(word) } }) return@mapNotNull null

            val fields = blocks.mapNotNull { block -> searchableText(block, request) }
            val matchedTags = tags.filterTo(mutableSetOf()) { tag ->
                Tags.same(tag, request.tag) ||
                    tagWords.any { foldedTags.getValue(tag).contains(it) } ||
                    (request.inTags && (regex?.containsMatchIn(tag) ?: textWords.any { foldedTags.getValue(tag).contains(it) }))
            }

            val matches = when {
                regex != null -> (request.inTitle && regex.containsMatchIn(note.title)) || matchedTags.isNotEmpty() ||
                    fields.any { regex.containsMatchIn(it) }
                textWords.isEmpty() -> true
                else -> {
                    val haystack = buildList {
                        if (request.inTitle) add(TextNormalizer.fold(note.title))
                        if (request.inTags) addAll(foldedTags.values)
                        fields.forEach { add(TextNormalizer.fold(it)) }
                    }
                    textWords.all { word -> haystack.any { it.contains(word) } }
                }
            }
            if (!matches) return@mapNotNull null

            val titleMatches = if (request.inTitle) find(note.title) else emptyList()
            val hit = fields.asSequence().map { it to find(it) }.filter { it.second.isNotEmpty() }
                .maxByOrNull { (_, ranges) -> ranges.maxOf { it.last - it.first } }
            val (snippet, ranges) = if (hit != null) excerpt(hit.first, hit.second) else {
                preview(blocks, 160) to emptyList()
            }
            SearchResultItem(
                note = note,
                snippet = snippet,
                snippetMatches = ranges,
                titleMatches = titleMatches,
                matchedTags = matchedTags,
                parentFolderName = path(note.folderId, foldersById)
            )
        }.sortedWith(
            compareByDescending<SearchResultItem> { it.titleMatches.isNotEmpty() }
                .thenByDescending { it.matchedTags.isNotEmpty() }
                .thenByDescending { it.note.updatedAt }
        )
    }

    fun isValidRegex(pattern: String): Boolean = compile(pattern) != null

    /** Plain preview of a note, used on cards. */
    fun preview(blocks: List<BlockEntity>, maxLength: Int): String =
        blocks.asSequence()
            .filter { it.type != BlockType.DIVIDER }
            .map { MarkdownExporter.blockToPlainText(it).trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
            .take(maxLength)

    fun withDescendants(folderId: Long, folders: List<FolderEntity>): Set<Long> {
        val children = folders.groupBy { it.parentId }
        val found = linkedSetOf(folderId)
        val queue = ArrayDeque(listOf(folderId))
        while (queue.isNotEmpty()) {
            children[queue.removeFirst()].orEmpty().forEach { if (found.add(it.id)) queue.add(it.id) }
        }
        return found
    }

    // An invalid pattern (often one still being typed) falls back to plain search
    private fun compile(pattern: String): Regex? =
        try {
            Regex(pattern, setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
        } catch (_: Exception) {
            null
        }

    private fun findWords(text: String, words: List<String>, phrase: String): List<IntRange> {
        if (words.isEmpty()) return emptyList()
        val folded = TextNormalizer.foldWithMap(text)
        val needles = if (words.size > 1 && folded.text.contains(phrase)) listOf(phrase) else words
        val ranges = needles.flatMap { needle ->
            generateSequence(folded.text.indexOf(needle)) { folded.text.indexOf(needle, it + needle.length) }
                .takeWhile { it >= 0 }
                .map { folded.toSource(it until it + needle.length) }
                .toList()
        }.sortedBy { it.first }
        val merged = mutableListOf<IntRange>()
        ranges.forEach { r ->
            val last = merged.lastOrNull()
            if (last != null && r.first <= last.last) merged[merged.lastIndex] = last.first..maxOf(last.last, r.last)
            else merged += r
        }
        return merged
    }

    private fun excerpt(text: String, ranges: List<IntRange>): Pair<String, List<IntRange>> {
        val anchor = ranges.maxBy { it.last - it.first }
        val start = maxOf(0, anchor.first - CONTEXT)
        val end = minOf(text.length, maxOf(anchor.last + 1 + CONTEXT, start + 3 * CONTEXT))
        val prefix = if (start > 0) "…" else ""
        val snippet = prefix + text.substring(start, end) + if (end < text.length) "…" else ""
        val shift = prefix.length - start
        return snippet to ranges.filter { it.first >= start && it.last < end }.map { it.first + shift..it.last + shift }
    }

    private fun searchableText(block: BlockEntity, request: SearchRequest): String? = when (block.type) {
        BlockType.IMAGE -> block.meta.takeIf { request.inCaptions }
        BlockType.DIVIDER -> null
        BlockType.TABLE -> if (request.inContent) {
            TableCodec.decodeOrNull(block.content)?.joinToString("\n") { it.joinToString("  ") }
        } else null
        else -> block.content.takeIf { request.inContent }
    }

    private fun matchesType(block: BlockEntity, type: String): Boolean =
        if (type == "TEXT") BlockType.isRich(block.type) && block.content.isNotBlank() else block.type == type

    private fun path(folderId: Long?, folders: Map<Long, FolderEntity>): String {
        val names = mutableListOf<String>()
        var current = folderId?.let { folders[it] }
        while (current != null && names.size < 32) {
            names.add(0, current.name)
            current = current.parentId?.let { folders[it] }
        }
        return names.joinToString(" / ")
    }
}
