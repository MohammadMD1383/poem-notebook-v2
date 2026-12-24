package ir.mmd.androidDev.poemNotebook.data.utils

import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import ir.mmd.androidDev.poemNotebook.data.model.BlockType
import ir.mmd.androidDev.poemNotebook.data.richtext.InlineMarkdown
import ir.mmd.androidDev.poemNotebook.data.richtext.SpanCodec

object MarkdownParser {
    private val numbered = Regex("""^(\d{1,9})[.)] (.*)$""")
    private val checkbox = Regex("""^[-*+] \[([ xX])] ?(.*)$""")
    private val callout = Regex("""^> ?\[!(\w+)]\s*$""")
    private val image = Regex("""^!\[(.*?)]\((.+)\)$""")
    private val tableRule = Regex("""^\|?\s*:?-{3,}:?\s*(\|\s*:?-{3,}:?\s*)*\|?$""")

    class Document(val title: String, val tags: List<String>, val blocks: List<BlockEntity>)

    /** A whole file: a leading "# " heading is the title, followed by the header lines our own export writes. */
    fun parseDocument(md: String): Document {
        val blocks = parseMarkdownToBlocks(md).toMutableList()
        if (blocks.first().type != BlockType.H1) return Document("", emptyList(), blocks)
        val title = blocks.removeAt(0).content
        val tagLine = blocks.firstOrNull()?.takeIf { it.type == BlockType.PARAGRAPH && it.content.startsWith("Tags: ") }
        if (tagLine != null) blocks.removeAt(0)
        if (blocks.firstOrNull()?.type == BlockType.DIVIDER) blocks.removeAt(0)
        if (blocks.isEmpty()) blocks += BlockEntity(noteId = 0, type = BlockType.PARAGRAPH, content = "", orderIndex = 0)
        val tags = tagLine?.content?.removePrefix("Tags: ")?.let(Tags::parse).orEmpty()
        return Document(title, tags, blocks.mapIndexed { index, block -> block.copy(orderIndex = index) })
    }

    fun parseMarkdownToBlocks(md: String): List<BlockEntity> {
        val lines = md.lines()
        val blocks = mutableListOf<BlockEntity>()

        fun add(type: String, content: String, meta: String? = null) {
            val rich = if (BlockType.isRich(type)) InlineMarkdown.parse(content) else null
            blocks += BlockEntity(
                noteId = 0,
                type = type,
                content = rich?.text ?: content,
                orderIndex = blocks.size,
                meta = meta,
                spans = rich?.let { SpanCodec.encode(it.spans) }
            )
        }

        var i = 0

        /** Reads on for as long as lines keep matching, so a run of items becomes one block. */
        fun takeRun(pattern: (String) -> String?): List<String> {
            val run = mutableListOf<String>()
            while (i < lines.size) {
                run += pattern(lines[i].trim()) ?: break
                i++
            }
            return run
        }

        fun startsBlock(line: String, next: String?): Boolean =
            line.isEmpty() || line.startsWith("```") || headingOf(line) != null || line.startsWith("> ") ||
                bulletOf(line) != null || numbered.matches(line) || line == "---" || line == "***" ||
                image.matches(line) || (line.startsWith("|") && next != null && tableRule.matches(next))

        while (i < lines.size) {
            val line = lines[i].trim()
            val next = lines.getOrNull(i + 1)?.trim()
            val heading = headingOf(line)
            when {
                line.isEmpty() -> i++

                line.startsWith("```") -> {
                    val language = line.substring(3).trim()
                    val code = mutableListOf<String>()
                    i++
                    while (i < lines.size && !lines[i].trim().startsWith("```")) code += lines[i++]
                    i++
                    add(BlockType.CODE, code.joinToString("\n").trimEnd(), language)
                }

                heading != null -> {
                    add(heading.first, heading.second)
                    i++
                }

                callout.matches(line) -> {
                    val tone = callout.find(line)!!.groupValues[1].lowercase()
                    i++
                    add(BlockType.CALLOUT, takeRun { quoteOf(it) }.joinToString("\n"), tone)
                }

                quoteOf(line) != null -> add(BlockType.BLOCKQUOTE, takeRun { quoteOf(it) }.joinToString("\n"))

                line == "---" || line == "***" -> {
                    add(BlockType.DIVIDER, "")
                    i++
                }

                checkbox.matches(line) -> {
                    val flags = StringBuilder()
                    val items = takeRun { item ->
                        checkbox.find(item)?.let {
                            flags.append(if (it.groupValues[1] == " ") '0' else '1')
                            it.groupValues[2]
                        }
                    }
                    add(BlockType.CHECKLIST, items.joinToString("\n"), flags.toString())
                }

                bulletOf(line) != null -> add(BlockType.BULLET_LIST, takeRun { bulletOf(it) }.joinToString("\n"))

                numbered.matches(line) -> {
                    val first = numbered.find(line)!!.groupValues[1]
                    var expected = first.toLong()
                    // Sources often write "1." for every item, so a repeated first number also continues
                    val items = takeRun { item ->
                        numbered.find(item)
                            ?.takeIf { it.groupValues[1].toLong().let { n -> n == expected || n.toString() == first } }
                            ?.let { expected++; it.groupValues[2].trim() }
                    }
                    add(BlockType.NUMBER_LIST, items.joinToString("\n"), first)
                }

                image.matches(line) -> {
                    val match = image.find(line)!!
                    add(BlockType.IMAGE, match.groupValues[2], match.groupValues[1])
                    i++
                }

                line.startsWith("|") && next != null && tableRule.matches(next) -> {
                    val header = cellsOf(line)
                    i += 2
                    val rows = takeRun { if (it.startsWith("|")) it else null }.map { cellsOf(it) }
                    add(BlockType.TABLE, TableCodec.encode(listOf(header) + rows))
                }

                else -> {
                    val paragraph = mutableListOf(lines[i++].trimEnd())
                    while (i < lines.size && !startsBlock(lines[i].trim(), lines.getOrNull(i + 1)?.trim())) {
                        paragraph += lines[i++].trimEnd()
                    }
                    add(BlockType.PARAGRAPH, paragraph.joinToString("\n"))
                }
            }
        }

        if (blocks.isEmpty()) add(BlockType.PARAGRAPH, "")
        return blocks
    }

    private fun headingOf(line: String): Pair<String, String>? {
        val level = line.takeWhile { it == '#' }.length
        if (level !in 1..6 || line.getOrNull(level) != ' ') return null
        val type = when (level) {
            1 -> BlockType.H1
            2 -> BlockType.H2
            else -> BlockType.H3
        }
        return type to line.substring(level).trim()
    }

    private fun quoteOf(line: String): String? = when {
        line == ">" -> ""
        line.startsWith("> ") -> line.substring(2).trim()
        else -> null
    }

    private fun bulletOf(line: String): String? =
        if ((line.startsWith("* ") || line.startsWith("- ") || line.startsWith("+ ")) && !checkbox.matches(line)) {
            line.substring(2).trim()
        } else null

    private fun cellsOf(line: String): List<String> =
        line.trim().removePrefix("|").removeSuffix("|").split(Regex("""(?<!\\)\|"""))
            .map { it.trim().replace("\\|", "|") }
}
