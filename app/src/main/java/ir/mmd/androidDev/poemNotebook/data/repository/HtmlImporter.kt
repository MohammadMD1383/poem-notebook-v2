package ir.mmd.androidDev.poemNotebook.data.repository

import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import ir.mmd.androidDev.poemNotebook.data.model.BlockType
import ir.mmd.androidDev.poemNotebook.data.richtext.InlineStyle
import ir.mmd.androidDev.poemNotebook.data.richtext.RichText
import ir.mmd.androidDev.poemNotebook.data.richtext.Span
import ir.mmd.androidDev.poemNotebook.data.richtext.SpanCodec
import ir.mmd.androidDev.poemNotebook.data.richtext.Spans

/** Turns the HTML that the old app (Lowh-e-Anvar) stored for a note into blocks, keeping its formatting. */
object HtmlImporter {
    private val tokens = Regex("<!--.*?-->|<(/?)([a-zA-Z][a-zA-Z0-9]*)([^>]*)>", RegexOption.DOT_MATCHES_ALL)
    private val alignStyle = Regex("text-align\\s*:\\s*(center|left|right)", RegexOption.IGNORE_CASE)
    private val alignAttribute = Regex("\\balign\\s*=\\s*[\"']?(center|left|right)", RegexOption.IGNORE_CASE)
    private val href = Regex("href\\s*=\\s*[\"']([^\"']+)", RegexOption.IGNORE_CASE)
    private val entity = Regex("&(#\\d+|#[xX][0-9a-fA-F]+|\\w+);")
    private val containers = setOf("div", "p", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote", "li", "ul", "ol", "pre")
    private val inline = mapOf(
        "b" to InlineStyle.BOLD, "strong" to InlineStyle.BOLD,
        "i" to InlineStyle.ITALIC, "em" to InlineStyle.ITALIC,
        "u" to InlineStyle.UNDERLINE,
        "s" to InlineStyle.STRIKE, "strike" to InlineStyle.STRIKE, "del" to InlineStyle.STRIKE,
        "code" to InlineStyle.CODE,
        "mark" to InlineStyle.HIGHLIGHT + "amber",
    )

    private class Line(val type: String, val rich: RichText, val alignment: String?)
    private class Container(val tag: String, val alignment: String?)
    private class OpenStyle(val tag: String, val style: String?)

    fun parse(html: String): List<BlockEntity> {
        val lines = mutableListOf<Line>()
        val containers = mutableListOf<Container>()
        val styles = mutableListOf<OpenStyle>()
        val text = StringBuilder()
        val spans = mutableListOf<Span>()
        // True once a <br> or text was seen since the last line ended: tells an empty line from no line
        var lineOpen = false

        fun currentType(): String {
            val tags = containers.map { it.tag }
            return when {
                "h1" in tags -> BlockType.H1
                "h2" in tags -> BlockType.H2
                tags.any { it in setOf("h3", "h4", "h5", "h6") } -> BlockType.H3
                "blockquote" in tags -> BlockType.BLOCKQUOTE
                "li" in tags -> if (tags.lastOrNull { it == "ol" || it == "ul" } == "ol") BlockType.NUMBER_LIST else BlockType.BULLET_LIST
                else -> BlockType.PARAGRAPH
            }
        }

        fun endLine() {
            if (!lineOpen) return
            val raw = text.toString()
            val start = raw.indexOfFirst { !it.isWhitespace() }.let { if (it < 0) raw.length else it }
            val end = raw.trimEnd().length.coerceAtLeast(start)
            val rich = RichText(raw, Spans.normalize(spans, raw.length)).slice(start, end)
            lines += Line(currentType(), rich, containers.lastOrNull { it.alignment != null }?.alignment)
            text.clear()
            spans.clear()
            lineOpen = false
        }

        fun addText(raw: String) {
            val value = decode(raw.replace(Regex("[\\r\\n\\t]+"), " "))
            if (value.isEmpty() || (!lineOpen && value.isBlank())) return
            lineOpen = true
            val from = text.length
            text.append(value)
            styles.mapNotNull { it.style }.distinct().forEach { spans += Span(from, text.length, it) }
        }

        var position = 0
        for (match in tokens.findAll(html)) {
            addText(html.substring(position, match.range.first))
            position = match.range.last + 1
            val tag = match.groupValues[2].lowercase()
            val closing = match.groupValues[1] == "/"
            val attributes = match.groupValues[3]
            when {
                tag.isEmpty() -> Unit
                tag == "br" -> {
                    lineOpen = true
                    endLine()
                }
                tag == "hr" -> {
                    endLine()
                    lines += Line(BlockType.DIVIDER, RichText(""), null)
                }
                tag in this.containers -> {
                    endLine()
                    if (!closing) {
                        val align = alignStyle.find(attributes) ?: alignAttribute.find(attributes)
                        containers += Container(tag, align?.groupValues?.get(1)?.uppercase())
                    } else {
                        val index = containers.indexOfLast { it.tag == tag }
                        if (index >= 0) while (containers.size > index) containers.removeAt(containers.lastIndex)
                    }
                }
                closing -> styles.indexOfLast { it.tag == tag }.let { if (it >= 0) styles.removeAt(it) }
                attributes.trimEnd().endsWith("/") -> Unit
                tag == "a" -> styles += OpenStyle(tag, href.find(attributes)?.let { InlineStyle.LINK + decode(it.groupValues[1]) })
                else -> styles += OpenStyle(tag, inline[tag])
            }
        }
        addText(html.substring(position))
        endLine()
        return group(lines)
    }

    /** Neighbouring lines of one kind form one block. An empty line ends it, which keeps stanzas apart. */
    private fun group(lines: List<Line>): List<BlockEntity> {
        val blocks = mutableListOf<BlockEntity>()
        var run = mutableListOf<Line>()

        fun flush() {
            if (run.isEmpty()) return
            val rich = run.map { it.rich }.reduce { a, b -> a + RichText("\n") + b }
            blocks += BlockEntity(
                noteId = 0,
                type = run.first().type,
                content = rich.text,
                orderIndex = blocks.size,
                meta = if (run.first().type == BlockType.NUMBER_LIST) "1" else null,
                alignment = run.first().alignment,
                spans = SpanCodec.encode(rich.spans)
            )
            run = mutableListOf()
        }

        lines.forEach { line ->
            if (line.type == BlockType.DIVIDER) {
                flush()
                blocks += BlockEntity(noteId = 0, type = BlockType.DIVIDER, content = "", orderIndex = blocks.size)
                return@forEach
            }
            if (line.rich.text.isEmpty()) {
                flush()
                return@forEach
            }
            val previous = run.lastOrNull()
            val joins = previous != null && previous.type == line.type && previous.alignment == line.alignment &&
                line.type !in BlockType.HEADINGS
            if (!joins) flush()
            run += line
        }
        flush()
        if (blocks.isEmpty()) blocks += BlockEntity(noteId = 0, type = BlockType.PARAGRAPH, content = "", orderIndex = 0)
        return blocks
    }

    private fun decode(text: String): String = entity.replace(text) { match ->
        val name = match.groupValues[1]
        val code = when {
            name.startsWith("#x", ignoreCase = true) -> name.drop(2).toIntOrNull(16)
            name.startsWith("#") -> name.drop(1).toIntOrNull()
            else -> when (name.lowercase()) {
                "nbsp" -> ' '.code
                "amp" -> '&'.code
                "lt" -> '<'.code
                "gt" -> '>'.code
                "quot" -> '"'.code
                "apos" -> '\''.code
                "zwnj" -> 0x200C
                "zwj" -> 0x200D
                "lrm" -> 0x200E
                "rlm" -> 0x200F
                "laquo" -> 0xAB
                "raquo" -> 0xBB
                "hellip" -> 0x2026
                "ndash" -> 0x2013
                "mdash" -> 0x2014
                else -> null
            }
        }
        code?.takeIf(Character::isValidCodePoint)?.let { String(Character.toChars(it)) } ?: match.value
    }
}
