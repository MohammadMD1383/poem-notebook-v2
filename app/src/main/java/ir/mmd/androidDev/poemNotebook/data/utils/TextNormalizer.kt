package ir.mmd.androidDev.poemNotebook.data.utils

/**
 * Folds the many ways one Persian word can be typed into a single form, so that search does not depend
 * on the keyboard: Arabic and Persian yeh/kaf, vowel marks, half-spaces, digits and letter case.
 */
object TextNormalizer {
    /** Folded text plus, for each folded character, its index in the original text. */
    class Folded(val text: String, private val origin: IntArray, private val sourceLength: Int) {
        fun toSource(range: IntRange): IntRange {
            val start = origin[range.first]
            // Take in the marks that were dropped right after the last matched letter
            val end = if (range.last + 1 < origin.size) origin[range.last + 1] else sourceLength
            return start until maxOf(start + 1, end)
        }
    }

    fun fold(text: String): String = foldWithMap(text).text

    fun foldWithMap(text: String): Folded {
        val out = StringBuilder(text.length)
        val origin = IntArray(text.length)
        text.forEachIndexed { i, c ->
            val folded = foldChar(c)
            if (folded != null) {
                origin[out.length] = i
                out.append(folded)
            }
        }
        return Folded(out.toString(), origin.copyOf(out.length), text.length)
    }

    private fun foldChar(c: Char): Char? = when (c) {
        'ي', 'ى', 'ئ' -> 'ی'
        'ك' -> 'ک'
        'ة', 'ۀ' -> 'ه'
        'أ', 'إ', 'آ', 'ٱ' -> 'ا'
        'ؤ' -> 'و'
        in '\u064B'..'\u065F', '\u0670', '\u0640' -> null // harakat, superscript alef, tatweel
        in '\u200B'..'\u200F', '\uFEFF' -> null // half-space and direction marks
        in '۰'..'۹' -> '0' + (c - '۰')
        in '٠'..'٩' -> '0' + (c - '٠')
        '\u00A0' -> ' '
        else -> c.lowercaseChar()
    }

    fun isRtlChar(c: Char): Boolean =
        c.code in 0x0590..0x08FF || c.code in 0xFB1D..0xFDFF || c.code in 0xFE70..0xFEFC

    /** Direction of the first letter, or null when the text has none (digits and symbols are neutral). */
    fun isRtl(text: String): Boolean? = text.firstOrNull { it.isLetter() }?.let(::isRtlChar)
}
