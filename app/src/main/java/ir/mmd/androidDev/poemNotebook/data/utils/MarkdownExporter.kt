package ir.mmd.androidDev.poemNotebook.data.utils

import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import ir.mmd.androidDev.poemNotebook.data.model.BlockType
import ir.mmd.androidDev.poemNotebook.data.richtext.InlineMarkdown
import ir.mmd.androidDev.poemNotebook.data.richtext.RichText
import ir.mmd.androidDev.poemNotebook.data.richtext.SpanCodec

object MarkdownExporter {

    fun getAsMarkdownString(title: String, tags: String, blocks: List<BlockEntity>): String {
        val sb = StringBuilder("# $title\n\n")
        if (tags.isNotBlank()) sb.append("**Tags**: $tags\n\n")
        sb.append("---\n\n")
        blocks.forEach { sb.append(blockToMarkdown(it)).append("\n\n") }
        return sb.toString()
    }

    /** Readable text without any markup, for the clipboard and other apps. */
    fun getAsPlainText(title: String, blocks: List<BlockEntity>): String =
        (listOf(title) + blocks.map { blockToPlainText(it) }).filter { it.isNotBlank() }.joinToString("\n\n")

    fun blockToPlainText(b: BlockEntity): String = when (b.type) {
        BlockType.TABLE -> TableCodec.decodeOrNull(b.content)
            ?.joinToString("\n") { it.joinToString("\t") }.orEmpty()
        BlockType.IMAGE -> b.meta.orEmpty()
        BlockType.DIVIDER -> "———"
        BlockType.BULLET_LIST -> b.content.lines().joinToString("\n") { "• $it" }
        BlockType.NUMBER_LIST -> numbered(b.content.lines(), b.meta)
        BlockType.CHECKLIST -> b.content.lines()
            .mapIndexed { i, line -> (if (b.meta?.getOrNull(i) == '1') "☑ " else "☐ ") + line }
            .joinToString("\n")
        else -> b.content
    }

    private fun blockToMarkdown(b: BlockEntity): String {
        val text = if (BlockType.isRich(b.type)) {
            InlineMarkdown.render(RichText(b.content, SpanCodec.decode(b.spans, b.content.length)))
        } else b.content
        val lines = text.split("\n")
        return when (b.type) {
            BlockType.H1 -> "# $text"
            BlockType.H2 -> "## $text"
            BlockType.H3 -> "### $text"
            BlockType.BULLET_LIST -> lines.joinToString("\n") { "* $it" }
            BlockType.NUMBER_LIST -> numbered(lines, b.meta)
            BlockType.CHECKLIST -> lines
                .mapIndexed { i, line -> (if (b.meta?.getOrNull(i) == '1') "- [x] " else "- [ ] ") + line }
                .joinToString("\n")
            BlockType.BLOCKQUOTE -> lines.joinToString("\n") { "> $it" }
            BlockType.CALLOUT -> "> [!${(b.meta ?: "note").uppercase()}]\n" + lines.joinToString("\n") { "> $it" }
            BlockType.CODE -> "```${b.meta.orEmpty()}\n$text\n```"
            BlockType.TABLE -> tableToMarkdown(b.content)
            BlockType.DIVIDER -> "---"
            BlockType.IMAGE -> "![${b.meta.orEmpty()}](${b.content})"
            else -> text
        }
    }

    private fun numbered(lines: List<String>, meta: String?): String {
        val first = meta?.toIntOrNull() ?: 1
        return lines.mapIndexed { i, line -> "${first + i}. $line" }.joinToString("\n")
    }

    private fun tableToMarkdown(content: String): String {
        val rows = TableCodec.decodeOrNull(content) ?: return content
        fun row(cells: List<String>) =
            cells.joinToString(" | ", "| ", " |") { it.replace("|", "\\|").replace("\n", " ") }
        return (listOf(row(rows.first()), row(rows.first().map { "---" })) + rows.drop(1).map(::row)).joinToString("\n")
    }
}
