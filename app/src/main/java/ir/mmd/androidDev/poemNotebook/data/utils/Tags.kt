package ir.mmd.androidDev.poemNotebook.data.utils

/** Tags are stored as one comma-separated string. This is the only place that splits or joins it. */
object Tags {
    private val separators = charArrayOf(',', '،', ';', '؛', '\n')

    fun parse(stored: String): List<String> =
        stored.split(*separators)
            .map { clean(it) }
            .filter { it.isNotEmpty() }
            .distinctBy { TextNormalizer.fold(it) }

    fun join(tags: List<String>): String = parse(tags.joinToString(",")).joinToString(",")

    fun clean(raw: String): String = raw.trim().trimStart('#').trim()

    fun same(a: String, b: String): Boolean =
        TextNormalizer.fold(clean(a)) == TextNormalizer.fold(clean(b))
}
