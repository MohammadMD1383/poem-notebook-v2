package ir.mmd.androidDev.poemNotebook.data.richtext

/** Converts inline formatting to and from Markdown. */
object InlineMarkdown {
    private class Marker(val open: String, val style: String, val close: String = open)

    private val markers = listOf(
        Marker("**", InlineStyle.BOLD),
        Marker("__", InlineStyle.BOLD),
        Marker("~~", InlineStyle.STRIKE),
        Marker("==", InlineStyle.HIGHLIGHT + "amber"),
        Marker("<u>", InlineStyle.UNDERLINE, "</u>"),
        Marker("`", InlineStyle.CODE),
        Marker("*", InlineStyle.ITALIC),
        Marker("_", InlineStyle.ITALIC),
    )

    fun looksFormatted(text: String): Boolean = parse(text).spans.isNotEmpty()

    /** Only well-formed pairs count, so a lone star in a poem stays a star. */
    fun parse(source: String): RichText {
        val out = StringBuilder()
        val spans = mutableListOf<Span>()
        parseInto(source, out, spans)
        return RichText(out.toString(), Spans.normalize(spans, out.length))
    }

    private fun parseInto(source: String, out: StringBuilder, spans: MutableList<Span>) {
        var i = 0
        outer@ while (i < source.length) {
            if (source[i] == '[') {
                val link = linkRegex.matchAt(source, i)
                if (link != null) {
                    val start = out.length
                    parseInto(link.groupValues[1], out, spans)
                    spans += Span(start, out.length, InlineStyle.LINK + link.groupValues[2])
                    i = link.range.last + 1
                    continue
                }
            }
            for (marker in markers) {
                if (!source.startsWith(marker.open, i)) continue
                val from = i + marker.open.length
                // "_" inside a word (snake_case) is not emphasis
                if (marker.open[0] == '_' && i > 0 && source[i - 1].isLetterOrDigit()) continue
                val end = source.indexOf(marker.close, from)
                if (end <= from) continue
                val inner = source.substring(from, end)
                if ('\n' in inner || inner.first().isWhitespace() || inner.last().isWhitespace()) continue
                val start = out.length
                if (marker.style == InlineStyle.CODE) out.append(inner) else parseInto(inner, out, spans)
                spans += Span(start, out.length, marker.style)
                i = end + marker.close.length
                continue@outer
            }
            out.append(source[i])
            i++
        }
    }

    private val linkRegex = Regex("""\[([^\[\]\n]+)]\(([^()\s]+)\)""")

    fun render(rich: RichText): String {
        if (rich.spans.isEmpty()) return rich.text
        var offset = 0
        return rich.text.split("\n").joinToString("\n") { line ->
            val part = rich.slice(offset, offset + line.length)
            offset += line.length + 1
            renderLine(part)
        }
    }

    private fun renderLine(line: RichText): String {
        val cuts = (line.spans.flatMap { listOf(it.start, it.end) } + 0 + line.text.length).distinct().sorted()
        val out = StringBuilder()
        // Markers have to nest, so close down to the first style that ends and reopen what is left
        val open = mutableListOf<Pair<String, String>>() // style and the marker that will close it
        // Spaces go outside of the markers: "**word **" is not bold in Markdown
        var spaces = ""
        for (i in cuts.indices) {
            val at = cuts[i]
            val segment = if (i + 1 < cuts.size) line.text.substring(at, cuts[i + 1]) else ""
            val active = if (segment.isBlank()) open.map { it.first }.filter { style -> line.spans.any { it.style == style && it.start <= at && it.end > at } } else {
                line.spans.filter { it.start <= at && it.end > at }.sortedWith(compareBy({ -it.end }, { it.style })).map { it.style }
            }
            val keep = open.zip(active).takeWhile { (a, b) -> a.first == b }.size
            while (open.size > keep) out.append(open.removeAt(open.lastIndex).second)
            out.append(spaces)
            val words = segment.trimStart()
            out.append(segment, 0, segment.length - words.length)
            active.drop(keep).forEach { style ->
                val end = line.spans.first { it.style == style && it.start <= at && it.end > at }.end
                val (opening, closing) = markersFor(style, inWord = isLetter(line.text, at - 1) || isLetter(line.text, end))
                out.append(opening)
                open += style to closing
            }
            spaces = words.substring(words.trimEnd().length)
            out.append(words.trimEnd())
        }
        return out.append(spaces).toString()
    }

    private fun isLetter(text: String, index: Int) = text.getOrNull(index)?.isLetterOrDigit() == true

    private fun markersFor(style: String, inWord: Boolean): Pair<String, String> = when {
        style.startsWith(InlineStyle.LINK) -> "[" to "](${style.removePrefix(InlineStyle.LINK)})"
        style.startsWith(InlineStyle.HIGHLIGHT) -> "==" to "=="
        // Stars next to the stars of bold text would be ambiguous
        style == InlineStyle.ITALIC && !inWord -> "_" to "_"
        else -> markers.firstOrNull { it.style == style }?.let { it.open to it.close } ?: ("" to "")
    }
}
