package ir.mmd.androidDev.poemNotebook.data.richtext

import org.json.JSONArray

/**
 * Inline style codes. Stored in user databases and backups: never change the meaning of one.
 * Colors are palette keys rather than hex values, so they stay readable in light and dark themes.
 */
object InlineStyle {
    const val BOLD = "b"
    const val ITALIC = "i"
    const val UNDERLINE = "u"
    const val STRIKE = "s"
    const val CODE = "c"
    const val HIGHLIGHT = "h:"
    const val COLOR = "f:"
    const val LINK = "a:"

    val PALETTE = listOf("amber", "rose", "violet", "blue", "teal", "green")

    /** Styles sharing a group replace each other, for example two text colors. */
    fun group(style: String): String = style.substringBefore(':', style) + if (':' in style) ":" else ""
}

data class Span(val start: Int, val end: Int, val style: String)

data class RichText(val text: String, val spans: List<Span> = emptyList()) {

    fun slice(start: Int, end: Int): RichText = RichText(
        text.substring(start, end),
        Spans.normalize(spans.map { it.copy(start = it.start - start, end = it.end - start) }, end - start)
    )

    operator fun plus(other: RichText): RichText = RichText(
        text + other.text,
        Spans.normalize(
            spans + other.spans.map { it.copy(start = it.start + text.length, end = it.end + text.length) },
            text.length + other.text.length
        )
    )

    /** Styles covering all of [start, end), or for a bare cursor the ones that typing would continue. */
    fun stylesAt(start: Int, end: Int): Set<String> {
        if (start == end) {
            if (start == 0) return emptySet()
            return spans.filter {
                it.start < start && it.end >= start &&
                    !(it.end == start && it.style.startsWith(InlineStyle.LINK))
            }.map { it.style }.toSet()
        }
        return spans.filter { it.start <= start && it.end >= end }.map { it.style }.toSet()
    }

    fun toggle(start: Int, end: Int, style: String): RichText =
        if (style in stylesAt(start, end)) clear(start, end, InlineStyle.group(style)) else apply(start, end, style)

    fun apply(start: Int, end: Int, style: String): RichText {
        val cleared = clear(start, end, InlineStyle.group(style))
        return copy(spans = Spans.normalize(cleared.spans + Span(start, end, style), text.length))
    }

    /** Removes every style of one group in the range, or all formatting when group is null. */
    fun clear(start: Int, end: Int, group: String? = null): RichText {
        val out = spans.flatMap { span ->
            if ((group != null && InlineStyle.group(span.style) != group) || span.end <= start || span.start >= end) {
                listOf(span)
            } else {
                listOf(span.copy(end = start), span.copy(start = end))
            }
        }
        return copy(spans = Spans.normalize(out.filter { it.start < it.end }, text.length))
    }

    /** Carries the formatting over to an edited version of the text. */
    fun edit(newText: String, change: TextChange, typedStyles: Set<String>? = null): RichText {
        val removedEnd = change.start + change.removed
        val delta = change.inserted - change.removed
        val moved = spans.mapNotNull { span ->
            val grows = !span.style.startsWith(InlineStyle.LINK)
            fun map(offset: Int, isEnd: Boolean): Int = when {
                offset < change.start -> offset
                offset > removedEnd -> offset + delta
                // Pure insertion at the edge of a span: typing extends what it follows, not what it precedes
                change.removed == 0 -> if (isEnd && !grows) offset else offset + delta
                offset == change.start -> offset
                offset == removedEnd -> offset + delta
                else -> if (isEnd) change.start else change.start + change.inserted
            }
            span.copy(start = map(span.start, false), end = map(span.end, true)).takeIf { it.start < it.end }
        }
        var result = RichText(newText, Spans.normalize(moved, newText.length))
        if (typedStyles != null && change.inserted > 0) {
            val end = change.start + change.inserted
            result = result.clear(change.start, end)
            typedStyles.forEach { result = result.apply(change.start, end, it) }
        }
        return result
    }
}

/** One contiguous edit: at start, removed characters were replaced by inserted ones. */
data class TextChange(val start: Int, val removed: Int, val inserted: Int) {
    companion object {
        /** The cursor position settles ambiguous cases, such as typing a second "l" in "hel|lo". */
        fun between(old: String, new: String, cursor: Int): TextChange {
            val maxSuffix = minOf(old.length, new.length - cursor.coerceIn(0, new.length))
            var suffix = 0
            while (suffix < maxSuffix && old[old.length - 1 - suffix] == new[new.length - 1 - suffix]) suffix++
            val maxPrefix = minOf(old.length, new.length) - suffix
            var prefix = 0
            while (prefix < maxPrefix && old[prefix] == new[prefix]) prefix++
            return TextChange(prefix, old.length - suffix - prefix, new.length - suffix - prefix)
        }
    }
}

object Spans {
    fun normalize(spans: List<Span>, length: Int): List<Span> {
        if (spans.isEmpty()) return spans
        return spans
            .map { it.copy(start = it.start.coerceIn(0, length), end = it.end.coerceIn(0, length)) }
            .filter { it.start < it.end }
            .groupBy { it.style }
            .flatMap { (_, group) ->
                val merged = mutableListOf<Span>()
                group.sortedBy { it.start }.forEach { span ->
                    val last = merged.lastOrNull()
                    if (last != null && span.start <= last.end) {
                        merged[merged.lastIndex] = last.copy(end = maxOf(last.end, span.end))
                    } else {
                        merged += span
                    }
                }
                merged
            }
            .sortedWith(compareBy({ it.start }, { it.end }, { it.style }))
    }
}

/** Reads and writes BlockEntity.spans: [[start, end, "style"], ...] */
object SpanCodec {
    fun encode(spans: List<Span>): String? {
        if (spans.isEmpty()) return null
        val array = JSONArray()
        spans.forEach { array.put(JSONArray().put(it.start).put(it.end).put(it.style)) }
        return array.toString()
    }

    /** Never throws: formatting that cannot be read is dropped and the text itself is kept. */
    fun decode(stored: String?, length: Int): List<Span> {
        if (stored.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(stored)
            val spans = (0 until array.length()).map {
                val item = array.getJSONArray(it)
                Span(item.getInt(0), item.getInt(1), item.getString(2))
            }
            Spans.normalize(spans, length)
        } catch (_: Exception) {
            emptyList()
        }
    }
}
